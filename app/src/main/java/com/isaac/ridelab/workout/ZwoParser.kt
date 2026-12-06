package com.isaac.ridelab.workout

import java.io.ByteArrayInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ZwoParseError {
    FILE_TOO_LARGE,
    INVALID_XML,
    UNSUPPORTED_SPORT,
    NO_VALID_STEPS,
    TOO_MANY_STEPS,
    DURATION_OUT_OF_RANGE,
    INVALID_POWER
}

sealed interface ZwoParseResult {
    data class Success(val definition: WorkoutDefinition) : ZwoParseResult
    data class Failure(val error: ZwoParseError) : ZwoParseResult
}

/**
 * Pure Kotlin parser for Zwift `.zwo` workout XML files.
 * Enforces strict XML entity security, bounded step count, duration and power fraction checks.
 */
object ZwoParser {
    const val MAX_BYTES = 512 * 1024
    const val MAX_STEPS = 400
    const val MAX_REPEAT = 100
    const val MAX_TOTAL_SECONDS = 12 * 3600
    const val MIN_POWER_FRACTION = 0.05
    const val MAX_POWER_FRACTION = 3.0
    private const val MIN_CADENCE = 30
    private const val MAX_CADENCE = 160

    fun parse(
        rawBytes: ByteArray,
        key: String,
        fallbackName: String? = null
    ): ZwoParseResult {
        if (rawBytes.isEmpty()) return ZwoParseResult.Failure(ZwoParseError.INVALID_XML)
        if (rawBytes.size > MAX_BYTES) return ZwoParseResult.Failure(ZwoParseError.FILE_TOO_LARGE)

        val document = try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                isExpandEntityReferences = false
                runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            }
            // Strip optional UTF-8 BOM before parsing
            val offset = if (rawBytes.size >= 3 && rawBytes[0] == 0xEF.toByte() &&
                rawBytes[1] == 0xBB.toByte() && rawBytes[2] == 0xBF.toByte()) 3 else 0
            factory.newDocumentBuilder().parse(ByteArrayInputStream(rawBytes, offset, rawBytes.size - offset))
        } catch (_: Exception) {
            return ZwoParseResult.Failure(ZwoParseError.INVALID_XML)
        }

        val root = document.documentElement ?: return ZwoParseResult.Failure(ZwoParseError.INVALID_XML)
        if (!root.tagName.equals("workout_file", ignoreCase = true)) {
            return ZwoParseResult.Failure(ZwoParseError.INVALID_XML)
        }

        val sport = childText(root, "sportType")?.trim()?.lowercase()
        if (!sport.isNullOrEmpty() && sport != "bike" && sport != "cycling") {
            return ZwoParseResult.Failure(ZwoParseError.UNSUPPORTED_SPORT)
        }

        val name = childText(root, "name")?.trim()?.takeIf { it.isNotEmpty() }
            ?: fallbackName?.removeSuffix(".zwo")?.removeSuffix(".ZWO")?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Zwift Workout"
        val description = childText(root, "description")?.trim()?.takeIf { it.isNotEmpty() }
        val author = childText(root, "author")?.trim()?.takeIf { it.isNotEmpty() }
        val tags = parseTags(root)

        val workoutNode = childElement(root, "workout")
            ?: return ZwoParseResult.Failure(ZwoParseError.NO_VALID_STEPS)

        val steps = mutableListOf<WorkoutStep>()
        var totalSeconds = 0

        val children = workoutNode.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val el = node as Element
            val parsed = parseSegment(el) ?: continue
            when (parsed) {
                is SegmentResult.Error -> return ZwoParseResult.Failure(parsed.error)
                is SegmentResult.Steps -> {
                    for (step in parsed.items) {
                        if (steps.size >= MAX_STEPS) return ZwoParseResult.Failure(ZwoParseError.TOO_MANY_STEPS)
                        totalSeconds += step.durationSeconds
                        if (totalSeconds > MAX_TOTAL_SECONDS) {
                            return ZwoParseResult.Failure(ZwoParseError.DURATION_OUT_OF_RANGE)
                        }
                        steps.add(step)
                    }
                }
            }
        }

        if (steps.isEmpty()) return ZwoParseResult.Failure(ZwoParseError.NO_VALID_STEPS)

        return ZwoParseResult.Success(
            WorkoutDefinition(
                id = null,
                steps = steps,
                rampTest = false,
                fixedRamp = null,
                key = key,
                source = WorkoutSource.IMPORTED_ZWO,
                customName = name,
                customDescription = description,
                author = author,
                tags = tags
            )
        )
    }

    private sealed interface SegmentResult {
        data class Steps(val items: List<WorkoutStep>) : SegmentResult
        data class Error(val error: ZwoParseError) : SegmentResult
    }

    private fun parseSegment(el: Element): SegmentResult? {
        val tag = el.tagName.lowercase()
        val cues = parseCues(el)
        return when (tag) {
            "steadystate" -> {
                val dur = attrSeconds(el, "Duration") ?: return SegmentResult.Error(ZwoParseError.DURATION_OUT_OF_RANGE)
                val power = attrPower(el, "Power") ?: attrPower(el, "PowerLow")
                    ?: return SegmentResult.Error(ZwoParseError.INVALID_POWER)
                val cadence = attrCadence(el, "Cadence")
                SegmentResult.Steps(listOf(
                    WorkoutStep(WorkoutStepType.WORK, dur, WorkoutTarget.FtpPercent(power), cadence, filterCues(cues, 0, dur))
                ))
            }
            "warmup" -> {
                val dur = attrSeconds(el, "Duration") ?: return SegmentResult.Error(ZwoParseError.DURATION_OUT_OF_RANGE)
                val low = attrPower(el, "PowerLow") ?: attrPower(el, "Power")
                    ?: return SegmentResult.Error(ZwoParseError.INVALID_POWER)
                val high = attrPower(el, "PowerHigh") ?: low
                val target = rampOrSteady(low, high)
                val cadence = attrCadence(el, "Cadence")
                SegmentResult.Steps(listOf(
                    WorkoutStep(WorkoutStepType.WARMUP, dur, target, cadence, filterCues(cues, 0, dur))
                ))
            }
            "cooldown" -> {
                val dur = attrSeconds(el, "Duration") ?: return SegmentResult.Error(ZwoParseError.DURATION_OUT_OF_RANGE)
                val rawLow = attrPower(el, "PowerLow") ?: attrPower(el, "Power")
                    ?: return SegmentResult.Error(ZwoParseError.INVALID_POWER)
                val rawHigh = attrPower(el, "PowerHigh") ?: rawLow
                // Cooldown always slopes downward (some third-party exporters swap PowerLow/PowerHigh).
                val start = maxOf(rawLow, rawHigh)
                val end = minOf(rawLow, rawHigh)
                val target = rampOrSteady(start, end)
                val cadence = attrCadence(el, "Cadence")
                SegmentResult.Steps(listOf(
                    WorkoutStep(WorkoutStepType.COOLDOWN, dur, target, cadence, filterCues(cues, 0, dur))
                ))
            }
            "ramp" -> {
                val dur = attrSeconds(el, "Duration") ?: return SegmentResult.Error(ZwoParseError.DURATION_OUT_OF_RANGE)
                val low = attrPower(el, "PowerLow") ?: attrPower(el, "Power")
                    ?: return SegmentResult.Error(ZwoParseError.INVALID_POWER)
                val high = attrPower(el, "PowerHigh") ?: low
                val target = rampOrSteady(low, high)
                val cadence = attrCadence(el, "Cadence")
                SegmentResult.Steps(listOf(
                    WorkoutStep(WorkoutStepType.RAMP, dur, target, cadence, filterCues(cues, 0, dur))
                ))
            }
            "intervalst" -> {
                val repeat = attrDouble(el, "Repeat")?.roundToInt() ?: 1
                if (repeat !in 1..MAX_REPEAT) return SegmentResult.Error(ZwoParseError.TOO_MANY_STEPS)
                val onDur = attrSeconds(el, "OnDuration") ?: return SegmentResult.Error(ZwoParseError.DURATION_OUT_OF_RANGE)
                val offDur = attrSeconds(el, "OffDuration") ?: return SegmentResult.Error(ZwoParseError.DURATION_OUT_OF_RANGE)
                val onPower = attrPower(el, "OnPower") ?: return SegmentResult.Error(ZwoParseError.INVALID_POWER)
                val offPower = attrPower(el, "OffPower") ?: return SegmentResult.Error(ZwoParseError.INVALID_POWER)
                val onCadence = attrCadence(el, "Cadence")
                val offCadence = attrCadence(el, "CadenceResting")
                val expanded = mutableListOf<WorkoutStep>()
                var cursor = 0
                repeat(repeat) {
                    expanded.add(
                        WorkoutStep(
                            type = WorkoutStepType.WORK,
                            durationSeconds = onDur,
                            target = WorkoutTarget.FtpPercent(onPower),
                            targetCadence = onCadence,
                            cues = filterCues(cues, cursor, onDur)
                        )
                    )
                    cursor += onDur
                    expanded.add(
                        WorkoutStep(
                            type = WorkoutStepType.RECOVERY,
                            durationSeconds = offDur,
                            target = WorkoutTarget.FtpPercent(offPower),
                            targetCadence = offCadence,
                            cues = filterCues(cues, cursor, offDur)
                        )
                    )
                    cursor += offDur
                }
                SegmentResult.Steps(expanded)
            }
            "freeride", "maxeffort" -> {
                val dur = attrSeconds(el, "Duration") ?: return SegmentResult.Error(ZwoParseError.DURATION_OUT_OF_RANGE)
                val cadence = attrCadence(el, "Cadence")
                val type = if (tag == "maxeffort") WorkoutStepType.WORK else WorkoutStepType.FREE_RIDE
                SegmentResult.Steps(listOf(
                    WorkoutStep(type, dur, WorkoutTarget.FreeRide, cadence, filterCues(cues, 0, dur))
                ))
            }
            else -> null
        }
    }

    private fun rampOrSteady(start: Double, end: Double): WorkoutTarget =
        if (abs(start - end) < 1e-4) WorkoutTarget.FtpPercent(start) else WorkoutTarget.Ramp(start, end)

    private fun parseCues(el: Element): List<WorkoutCue> {
        val result = mutableListOf<WorkoutCue>()
        val children = el.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val child = node as Element
            if (!child.tagName.equals("textevent", ignoreCase = true)) continue
            val message = attrString(child, "message")?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            val offset = (attrDouble(child, "timeoffset")?.roundToInt() ?: 0).coerceAtLeast(0)
            result.add(WorkoutCue(offset, message))
        }
        return result.sortedBy { it.offsetSeconds }
    }

    private fun filterCues(all: List<WorkoutCue>, segmentStart: Int, duration: Int): List<WorkoutCue> =
        all.mapNotNull { cue ->
            val rel = cue.offsetSeconds - segmentStart
            if (rel in 0 until duration) WorkoutCue(rel, cue.message) else null
        }

    private fun parseTags(root: Element): List<String> {
        val tagsEl = childElement(root, "tags") ?: return emptyList()
        val list = mutableListOf<String>()
        val children = tagsEl.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val child = node as Element
            if (child.tagName.equals("tag", ignoreCase = true)) {
                attrString(child, "name")?.trim()?.takeIf { it.isNotEmpty() }?.let(list::add)
            }
        }
        return list.distinct().take(8)
    }

    private fun childElement(parent: Element, name: String): Element? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType == Node.ELEMENT_NODE && (node as Element).tagName.equals(name, ignoreCase = true)) {
                return node
            }
        }
        return null
    }

    private fun childText(parent: Element, name: String): String? =
        childElement(parent, name)?.textContent

    private fun attrString(el: Element, name: String): String? {
        val attrs = el.attributes
        for (i in 0 until attrs.length) {
            val item = attrs.item(i)
            if (item.nodeName.equals(name, ignoreCase = true)) return item.nodeValue
        }
        return null
    }

    private fun attrDouble(el: Element, name: String): Double? =
        attrString(el, name)?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() }

    private fun attrSeconds(el: Element, name: String): Int? =
        attrDouble(el, name)?.roundToInt()?.takeIf { it in 1..MAX_TOTAL_SECONDS }

    private fun attrPower(el: Element, name: String): Double? =
        attrDouble(el, name)?.takeIf { it in MIN_POWER_FRACTION..MAX_POWER_FRACTION }

    private fun attrCadence(el: Element, name: String): Int? =
        attrDouble(el, name)?.roundToInt()?.takeIf { it in MIN_CADENCE..MAX_CADENCE }
}
