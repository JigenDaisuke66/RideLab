package com.isaac.ridelab.ai.analysis

import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import kotlin.coroutines.coroutineContext
import kotlin.math.round

/**
 * Low-token snapshot collector for Lite mode and compact index header for SQL Agent mode.
 * Avoids scanning the entire history when reviewing a single ride or recent window.
 */
internal class AiLiteSnapshot(private val data: AiRideData) {

    /**
     * Collects a minimal, skill-scoped JSON payload for low-token single-turn analysis.
     * For single-ride reviews (or focused session), only queries the focused ride + 3-ride baseline.
     */
    suspend fun collectLite(
        skill: AiAnalysisSkill,
        now: Long,
        zoneId: String,
        question: String,
        availableBytes: Int,
        focusSessionId: Long? = null,
        progress: (List<AiToolTrace>) -> Unit = {}
    ): AiSummarySnapshot {
        val zone = ZoneId.of(zoneId)
        val profile = readProfile()

        // Fast path: focused single ride or RIDE_REVIEW skill -> never scan full history!
        if (focusSessionId != null || skill == AiAnalysisSkill.RIDE_REVIEW) {
            val recentMeta = queryRows(
                "SELECT id, startTimeEpochMillis, durationMillis, analyticsFtpWatts, bodyWeightKg " +
                    "FROM ride_sessions WHERE status = 'COMPLETED' AND startTimeEpochMillis <= $now " +
                    "ORDER BY startTimeEpochMillis DESC, id DESC LIMIT 4"
            )
            val targetId = focusSessionId ?: recentMeta.firstOrNull()?.optLong("id")
            val targetMeta = if (focusSessionId != null) {
                recentMeta.firstOrNull { it.optLong("id") == focusSessionId }
                    ?: queryRows(
                        "SELECT id, startTimeEpochMillis, durationMillis, analyticsFtpWatts, bodyWeightKg " +
                            "FROM ride_sessions WHERE id = $focusSessionId LIMIT 1"
                    ).firstOrNull()
            } else recentMeta.firstOrNull()

            val targetMetrics = targetId?.let { readCompactRide(it, targetMeta, zone, includeZonesAndEfforts = true) }
            val baseline = JSONArray()
            for (row in recentMeta.take(4)) {
                coroutineContext.ensureActive()
                val rid = row.optLong("id")
                if (rid == targetId) continue
                if (baseline.length() >= 3) break
                readCompactRide(rid, row, zone, includeZonesAndEfforts = false)?.let { baseline.put(it) }
            }

            val root = JSONObject()
                .put("mode", "lite_single_ride")
                .put("tz", zoneId)
                .put("profile", profile)
                .put("target_ride", targetMetrics ?: JSONObject.NULL)
            if (baseline.length() > 0) root.put("recent_baseline", baseline)

            // Trim baseline if needed to fit strict byte ceiling
            while (root.toString().toByteArray(Charsets.UTF_8).size > availableBytes && baseline.length() > 0) {
                baseline.remove(baseline.length() - 1)
            }
            val count = (if (targetMetrics != null) 1 else 0) + baseline.length()
            val trace = AiToolTrace("lite_ride_snapshot", """{"rides":$count,"focus":${targetId ?: "latest"}}""", null, false, count)
            progress(listOf(trace))
            val firstMs = targetMeta?.optLong("startTimeEpochMillis")
            return AiSummarySnapshot(
                json = root.toString(),
                traces = listOf(trace),
                basis = AiSummaryBasis(count, count, 0, firstMs, firstMs)
            )
        }

        // For ENDURANCE / FTP_EVIDENCE / TRAINING_TRENDS: use full aggregator then aggressively compact for low tokens.
        val full = AiCompatibilitySummary(data).collect(now, zoneId, progress, question, availableBytes.coerceAtLeast(2_400))
        val compactJson = compactSummaryJson(JSONObject(full.json), skill, availableBytes)
        return full.copy(json = compactJson)
    }

    /**
     * Ultra-compact read-only index prepended to SQL Agent's first turn (~120 tokens),
     * saving a full exploratory SQL round trip.
     */
    suspend fun collectAgentIndex(now: Long, zoneId: String, focusSessionId: Long? = null): String {
        val zone = ZoneId.of(zoneId)
        val profile = readProfile()
        val total = runCatching {
            queryRows("SELECT COUNT(*) AS n FROM ride_sessions WHERE status = 'COMPLETED'")
                .firstOrNull()?.optInt("n", 0) ?: 0
        }.getOrDefault(0)
        val recent = runCatching {
            queryRows(
                "SELECT id, startTimeEpochMillis, durationMillis, analyticsFtpWatts " +
                    "FROM ride_sessions WHERE status = 'COMPLETED' AND startTimeEpochMillis <= $now " +
                    "ORDER BY startTimeEpochMillis DESC, id DESC LIMIT 5"
            )
        }.getOrDefault(emptyList())

        val recentArr = JSONArray()
        for (r in recent) {
            val id = r.optLong("id")
            val start = r.optLong("startTimeEpochMillis")
            val dateStr = Instant.ofEpochMilli(start).atZone(zone).toLocalDate().toString()
            val min = (r.optLong("durationMillis") / 60_000L).toInt()
            val ftp = r.number("analyticsFtpWatts")?.toInt()
            recentArr.put(JSONArray().put(id).put(dateStr).put(min).put(ftp ?: JSONObject.NULL))
        }
        val idx = JSONObject()
            .put("completed_rides", total)
            .put("profile", profile)
            .put("recent_cols", JSONArray(listOf("id", "date", "min", "ftp_w")))
            .put("recent", recentArr)
        if (focusSessionId != null) idx.put("focused_session_id", focusSessionId)
        return idx.toString()
    }

    private suspend fun readProfile(): JSONObject {
        return try {
            val raw = JSONObject(data.query("SELECT ftpWatts, bodyWeightKg FROM user_profile"))
            val rows = raw.optJSONArray("rows")
            val first = rows?.optJSONArray(0)
            JSONObject().apply {
                first?.opt(0)?.takeIf { it != JSONObject.NULL }?.let { put("ftp_w", it) }
                first?.opt(1)?.takeIf { it != JSONObject.NULL }?.let { put("weight_kg", it) }
            }
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
            JSONObject()
        }
    }

    private suspend fun readCompactRide(
        sessionId: Long,
        meta: JSONObject?,
        zone: ZoneId,
        includeZonesAndEfforts: Boolean
    ): JSONObject? {
        val metrics = try {
            JSONObject(data.metrics(sessionId))
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
            return null
        }
        if (metrics.has("error")) return null
        val out = JSONObject().put("id", sessionId)
        meta?.number("startTimeEpochMillis")?.toLong()?.let { ms ->
            out.put("date", Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toString())
        }
        meta?.number("durationMillis")?.let { out.put("min", r1(it / 60_000.0)) }
        meta?.number("analyticsFtpWatts")?.toInt()?.let { out.put("ftp_w", it) }
        meta?.number("bodyWeightKg")?.let { out.put("kg", r1(it)) }

        copyRounded(metrics, out, "avg_power_w", "avg_w")
        copyRounded(metrics, out, "max_power_w", "max_w")
        copyRounded(metrics, out, "np_w", "np_w")
        copyRounded(metrics, out, "if", "if", 2)
        copyRounded(metrics, out, "tss", "tss")
        copyRounded(metrics, out, "avg_hr_bpm", "avg_hr")
        copyRounded(metrics, out, "max_hr_bpm", "max_hr")
        copyRounded(metrics, out, "avg_cadence_rpm", "avg_cad")
        copyRounded(metrics, out, "work_kj", "kj")
        copyRounded(metrics, out, "estimated_kcal", "kcal")
        copyRounded(metrics, out, "recorded_distance_km", "km")
        copyRounded(metrics, out, "power_coverage_pct", "pwr_cov")
        copyRounded(metrics, out, "hr_coverage_pct", "hr_cov")

        if (includeZonesAndEfforts) {
            metrics.optJSONArray("power_zones")?.let { zones ->
                val zPct = JSONArray()
                for (i in 0 until zones.length()) {
                    val z = zones.getJSONObject(i)
                    val pct = z.number("percent") ?: 0.0
                    zPct.put(r1(pct))
                }
                out.put("z1_z7_pct", zPct)
            }
            metrics.optJSONArray("best_efforts")?.let { efforts ->
                val eff = JSONObject()
                for (i in 0 until efforts.length()) {
                    val e = efforts.getJSONObject(i)
                    val sec = e.optInt("seconds")
                    val w = e.number("watts")
                    if (sec > 0 && w != null) eff.put("${sec}s", r1(w))
                }
                if (eff.length() > 0) out.put("best_w", eff)
            }
        }
        return out
    }

    private fun compactSummaryJson(json: JSONObject, skill: AiAnalysisSkill, maxBytes: Int): String {
        // Strip verbose static methodology essay and redundant null keys to save tokens.
        json.remove("methodology")
        json.optJSONObject("analysis_scope")?.apply {
            remove("budget_method")
            remove("focus")
        }
        if (skill == AiAnalysisSkill.ENDURANCE) {
            json.remove("yearly_trends")
            json.remove("ftp_history")
        } else if (skill == AiAnalysisSkill.FTP_EVIDENCE) {
            json.remove("monthly_trends")
        }
        val recent = json.optJSONArray("recent_rides")
        if (recent != null) {
            val keep = if (skill == AiAnalysisSkill.ENDURANCE) 6 else 4
            while (recent.length() > keep) recent.remove(recent.length() - 1)
        }
        roundAllNumbers(json)
        while (json.toString().toByteArray(Charsets.UTF_8).size > maxBytes) {
            when {
                json.has("monthly_trends") -> json.remove("monthly_trends")
                recent != null && recent.length() > 1 -> recent.remove(recent.length() - 1)
                json.has("yearly_trends") -> json.remove("yearly_trends")
                else -> break
            }
        }
        return json.toString()
    }

    private fun roundAllNumbers(node: Any?) {
        when (node) {
            is JSONObject -> {
                val keys = node.keys().asSequence().toList()
                for (k in keys) {
                    val v = node.opt(k)
                    when (v) {
                        is Double -> if (v.isFinite()) node.put(k, r2(v))
                        is JSONObject, is JSONArray -> roundAllNumbers(v)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val v = node.opt(i)
                    when (v) {
                        is Double -> if (v.isFinite()) node.put(i, r2(v))
                        is JSONObject, is JSONArray -> roundAllNumbers(v)
                    }
                }
            }
        }
    }

    private suspend fun queryRows(sql: String): List<JSONObject> {
        check(AiSqlPolicy.valid(sql))
        val result = JSONObject(data.query(sql))
        if (result.has("error")) throw AiAnalysisException(AiAnalysisError.STORAGE)
        val columns = result.getJSONArray("columns")
        val rows = result.getJSONArray("rows")
        return (0 until rows.length()).map { i ->
            JSONObject().apply {
                val row = rows.getJSONArray(i)
                for (j in 0 until columns.length()) put(columns.getString(j), row.get(j))
            }
        }
    }

    private fun copyRounded(src: JSONObject, dst: JSONObject, srcKey: String, dstKey: String, decimals: Int = 1) {
        src.number(srcKey)?.let { dst.put(dstKey, if (decimals == 2) r2(it) else r1(it)) }
    }

    private fun r1(v: Double): Double = round(v * 10.0) / 10.0
    private fun r2(v: Double): Double = round(v * 100.0) / 100.0
}
