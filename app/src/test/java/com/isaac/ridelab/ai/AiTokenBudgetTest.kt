package com.isaac.ridelab.ai

import com.isaac.ridelab.ai.analysis.*
import com.isaac.ridelab.ui.ai.AiAnalysisController
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class AiTokenBudgetTest {
    private val now = Instant.parse("2026-12-06T12:00:00Z").toEpochMilli()
    private val config = AiConfiguration(AiProvider.OPENAI, model = "gpt-4o-mini", apiKey = "key")

    private inner class FakeRideData : AiRideData {
        val queries = mutableListOf<String>()
        val metricsCalls = mutableListOf<Long>()
        override suspend fun query(sql: String): String {
            queries += sql
            assertTrue(AiSqlPolicy.valid(sql))
            return when {
                sql.contains("user_profile") -> AiSqlRows(listOf("ftpWatts", "bodyWeightKg"), listOf(listOf(220, 68.5))).compactJson()
                sql.contains("COUNT(*)") -> AiSqlRows(listOf("n"), listOf(listOf(42))).compactJson()
                sql.contains("LIMIT 4") || sql.contains("LIMIT 5") -> AiSqlRows(
                    listOf("id", "startTimeEpochMillis", "durationMillis", "analyticsFtpWatts", "bodyWeightKg"),
                    listOf(
                        listOf(42L, now - 3600_000L, 3600_000L, 220, 68.5),
                        listOf(41L, now - 86400_000L, 2700_000L, 220, 68.5)
                    )
                ).compactJson()
                else -> AiSqlRows(listOf("id"), listOf(listOf(42L))).compactJson()
            }
        }
        override suspend fun metrics(sessionId: Long): String {
            metricsCalls += sessionId
            return JSONObject()
                .put("session_id", sessionId)
                .put("avg_power_w", 195.4444)
                .put("np_w", 208.1111)
                .put("if", 0.9459)
                .put("tss", 89.2)
                .put("avg_hr_bpm", 152.3)
                .toString()
        }
    }

    @Test
    fun liteSingleRideModeSkipsFullHistoryScanAndKeepsPayloadSmall() = runBlocking {
        val data = FakeRideData()
        var capturedPayload = ""
        val model = object : AiAnalysisModel {
            override fun start(configuration: AiConfiguration, system: String, question: String): AiModelConversation {
                capturedPayload = question
                return object : AiModelConversation {
                    override suspend fun next(allowTools: Boolean): AiAnalysisReply {
                        assertFalse(allowTools)
                        return AiAnalysisReply("Great ride!", usage = AiTokenUsage(320, 120))
                    }
                    override fun addResults(reply: AiAnalysisReply, results: List<String>) = error("No tools")
                }
            }
        }
        val answer = AiAnalysisEngine(model, data).analyzeLite(
            config = config,
            system = AiAnalysisInstructions.lite("Review focus", "zh-CN", now, "UTC"),
            question = "Review ride",
            skill = AiAnalysisSkill.RIDE_REVIEW,
            now = now,
            zoneId = "UTC",
            tier = AiTokenTier.ECONOMY,
            focusSessionId = 42L
        )
        assertEquals("Great ride!", answer.text)
        assertEquals(1, answer.requests)
        // Must only read target ride + recent baseline, never scan all 42 historical rides
        assertTrue(data.metricsCalls.size <= 4)
        assertTrue("Lite payload should stay very compact", capturedPayload.toByteArray().size < 1800)
        assertTrue(capturedPayload.contains("lite_single_ride"))
    }

    @Test
    fun sqlAgentPrewarmsIndexAndGracefullyWrapsUpAtTokenBudget() = runBlocking {
        val data = FakeRideData()
        val permissions = mutableListOf<Boolean>()
        var promptReceived = ""
        var turn = 0
        val model = object : AiAnalysisModel {
            override fun start(configuration: AiConfiguration, system: String, question: String): AiModelConversation {
                promptReceived = question
                return object : AiModelConversation {
                    override suspend fun next(allowTools: Boolean): AiAnalysisReply {
                        permissions += allowTools
                        return if (turn++ == 0) {
                            // Consume 3500 tokens (>= 75% of ECONOMY 4000 cap) during turn 1
                            AiAnalysisReply(
                                calls = listOf(AiToolCall("c1", "query_sql", JSONObject().put("sql", "SELECT id FROM ride_sessions LIMIT 1"))),
                                usage = AiTokenUsage(2500, 1000)
                            )
                        } else {
                            // Turn 2 must have allowTools = false so agent wraps up cleanly instead of looping
                            AiAnalysisReply("Budget-aware final summary", usage = AiTokenUsage(200, 150))
                        }
                    }
                    override fun addResults(reply: AiAnalysisReply, results: List<String>) = Unit
                }
            }
        }
        val answer = AiAnalysisEngine(model, data).analyzeAgent(
            config = config,
            system = AiAnalysisInstructions.system("skill", "en", now, "UTC"),
            question = "Deep dive",
            now = now,
            zoneId = "UTC",
            tier = AiTokenTier.ECONOMY,
            focusSessionId = 42L
        )
        assertTrue(promptReceived.contains("\"focused_session_id\":42"))
        assertEquals(listOf(true, false), permissions)
        assertTrue(answer.budgetStopped)
        assertEquals("Budget-aware final summary", answer.text)
        assertEquals(3850L, answer.usage.total)
    }

    @Test
    fun allowPartialOnLengthPreservesGeneratedTextInsteadOfThrowing() {
        val wire = AiAnalysisWire(config, "system", "question", toolsEnabled = false, maxOutputTokens = 1024, allowPartialOnLength = true)
        val reply = wire.parse(200, """{"choices":[{"finish_reason":"length","message":{"content":"Useful partial report"}}],"usage":{"prompt_tokens":100,"completion_tokens":1024}}""")
        assertTrue(reply.truncated)
        assertEquals("Useful partial report", reply.text)
    }

    @Test
    fun focusRidePrefillsWithoutSendingNetworkRequest() = runBlocking {
        var sent = 0
        val store = object : AiSettingsStore {
            override suspend fun read() = AiPreferences()
            override suspend fun save(preferences: AiPreferences) = Unit
        }
        val controller = AiAnalysisController(
            this, store,
            AiAnalysisEngine(AiAnalysisModel { _, _, _ -> sent++; error("Must not send") }, FakeRideData()),
            { "skill" }
        )
        controller.focusRide(42L, "2026-12-06", "Review my ride on 2026-12-06")
        yield()
        assertEquals(0, sent)
        assertEquals(42L, controller.state.value.focusSessionId)
        assertEquals("2026-12-06", controller.state.value.focusRideLabel)
        assertEquals("Review my ride on 2026-12-06", controller.state.value.question)
        controller.clearFocus()
        assertNull(controller.state.value.focusSessionId)
    }
}
