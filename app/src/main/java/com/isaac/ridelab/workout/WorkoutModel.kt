package com.isaac.ridelab.workout

import com.isaac.ridelab.ble.fec.TrainerErgProfile
import kotlin.math.roundToInt

enum class WorkoutId { RECOVERY_30, ENDURANCE_45, SWEET_SPOT, FTP_RAMP, INITIAL_FTP_RAMP }
enum class WorkoutSource { BUILT_IN, IMPORTED_ZWO }
enum class WorkoutStepType { WARMUP, WORK, RECOVERY, COOLDOWN, RAMP, FREE_RIDE }

/** Timed coach/prompt text inside a single step (seconds from the start of that step). */
data class WorkoutCue(val offsetSeconds: Int, val message: String) {
    init {
        require(offsetSeconds >= 0)
        require(message.isNotBlank())
    }
}

sealed interface WorkoutTarget {
    data class FtpPercent(val fraction: Double) : WorkoutTarget
    data class AbsolutePower(val watts: Int) : WorkoutTarget
    data class Ramp(val startFraction: Double, val endFraction: Double) : WorkoutTarget
    data object FreeRide : WorkoutTarget
}

data class WorkoutStep(
    val type: WorkoutStepType,
    val durationSeconds: Int,
    val target: WorkoutTarget,
    val targetCadence: Int? = null,
    val cues: List<WorkoutCue> = emptyList()
) {
    init {
        require(durationSeconds > 0)
        if (targetCadence != null) require(targetCadence > 0)
    }
}

data class FixedRamp(val startWatts: Int, val incrementWatts: Int) {
    init { require(startWatts > 0 && incrementWatts > 0) }
}

data class WorkoutDefinition(
    val id: WorkoutId?,
    val steps: List<WorkoutStep>,
    val rampTest: Boolean = false,
    val fixedRamp: FixedRamp? = null,
    val key: String = id?.let(BuiltInWorkouts::keyOf) ?: "",
    val source: WorkoutSource = WorkoutSource.BUILT_IN,
    val customName: String? = null,
    val customDescription: String? = null,
    val author: String? = null,
    val tags: List<String> = emptyList()
) {
    init { require(steps.isNotEmpty()) }

    val requiresFtp: Boolean get() = (rampTest && fixedRamp == null) ||
        steps.any { it.target is WorkoutTarget.FtpPercent || it.target is WorkoutTarget.Ramp }

    val totalDurationSeconds: Int get() = steps.sumOf { it.durationSeconds }

    /**
     * Estimated planned TSS using standard IF^2 * hours * 100 formula.
     * Returns null for open-ended ramp tests or courses containing non-FTP/free-ride segments without FTP.
     */
    fun estimatedTss(ftp: Int? = null): Double? {
        if (rampTest) return null
        var weightedSeconds = 0.0
        var hasIntensity = false
        for (step in steps) {
            val intensity = when (val t = step.target) {
                is WorkoutTarget.FtpPercent -> t.fraction
                is WorkoutTarget.Ramp -> (t.startFraction + t.endFraction) / 2.0
                is WorkoutTarget.AbsolutePower -> if (ftp != null && ftp > 0) t.watts.toDouble() / ftp else return null
                WorkoutTarget.FreeRide -> 0.55
            }
            if (intensity > 0.0) {
                weightedSeconds += step.durationSeconds * intensity * intensity
                hasIntensity = true
            }
        }
        return if (hasIntensity) weightedSeconds / 36.0 else null
    }

    fun step(index: Int, ftp: Int?, profile: TrainerErgProfile): WorkoutStep? {
        if (index < 0) return null
        steps.getOrNull(index)?.let { return it }
        if (!rampTest || fixedRamp == null && ftp == null) return null
        val stage = index - steps.size
        fun target(stage: Int) = fixedRamp?.let { it.startWatts + it.incrementWatts * stage }
            ?: (ftp!! * (1 + .06 * stage)).roundToInt()
        // Visit the clamped ceiling once, then finish; never hold at maximum indefinitely.
        if (stage > 0 && target(stage - 1) >= profile.maxErgWatts) return null
        return WorkoutStep(WorkoutStepType.RAMP, 60,
            WorkoutTarget.AbsolutePower(profile.clamp(target(stage))))
    }
}

object BuiltInWorkouts {
    fun keyOf(id: WorkoutId): String = "builtin:${id.name.lowercase()}"

    private fun step(type: WorkoutStepType, minutes: Int, fraction: Double) =
        WorkoutStep(type, minutes * 60, WorkoutTarget.FtpPercent(fraction))

    val all = listOf(
        WorkoutDefinition(WorkoutId.RECOVERY_30, listOf(step(WorkoutStepType.RECOVERY, 30, .50))),
        WorkoutDefinition(WorkoutId.ENDURANCE_45, listOf(step(WorkoutStepType.WARMUP, 5, .50),
            step(WorkoutStepType.WORK, 35, .65), step(WorkoutStepType.COOLDOWN, 5, .45))),
        WorkoutDefinition(WorkoutId.SWEET_SPOT, buildList {
            add(step(WorkoutStepType.WARMUP, 5, .50)); add(step(WorkoutStepType.WARMUP, 5, .65))
            repeat(3) { index ->
                add(step(WorkoutStepType.WORK, 10, .90))
                if (index < 2) add(step(WorkoutStepType.RECOVERY, 5, .55))
            }
            add(step(WorkoutStepType.COOLDOWN, 5, .45))
        }),
        WorkoutDefinition(WorkoutId.FTP_RAMP, listOf(step(WorkoutStepType.WARMUP, 5, .50),
            step(WorkoutStepType.WARMUP, 5, .60)), rampTest = true),
        WorkoutDefinition(WorkoutId.INITIAL_FTP_RAMP,
            listOf(WorkoutStep(WorkoutStepType.WARMUP, 5 * 60, WorkoutTarget.AbsolutePower(50))),
            rampTest = true, fixedRamp = FixedRamp(50, 10)),
    )

    fun find(id: WorkoutId) = all.first { it.id == id }
    fun findByKey(key: String): WorkoutDefinition? = all.firstOrNull { it.key == key }
}

/** Nearest whole watt, then clamp to device capabilities; no protocol limits here. */
fun workoutWatts(target: WorkoutTarget, ftp: Int?, profile: TrainerErgProfile, progress: Double = 0.0): Int? {
    val value = when (target) {
        is WorkoutTarget.FtpPercent -> {
            require(target.fraction.isFinite() && target.fraction >= 0)
            require(ftp != null && ftp > 0); ftp * target.fraction
        }
        is WorkoutTarget.AbsolutePower -> { require(target.watts >= 0); target.watts.toDouble() }
        is WorkoutTarget.Ramp -> {
            require(ftp != null && ftp > 0)
            require(target.startFraction.isFinite() && target.endFraction.isFinite() &&
                target.startFraction >= 0 && target.endFraction >= 0 && progress.isFinite())
            ftp * (target.startFraction + (target.endFraction - target.startFraction) * progress.coerceIn(0.0, 1.0))
        }
        WorkoutTarget.FreeRide -> return null
    }
    require(value.isFinite())
    return value.coerceIn(profile.minErgWatts.toDouble(), profile.maxErgWatts.toDouble()).roundToInt()
}
