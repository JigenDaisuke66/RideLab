package com.isaac.ridelab.ui.ai

import com.isaac.ridelab.ai.*
import com.isaac.ridelab.ai.analysis.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZoneId

data class AiAnalysisUiState(
    val question: String = "",
    val skill: AiAnalysisSkill = AiAnalysisSkill.RIDE_REVIEW,
    val mode: AiAnalysisMode = AiAnalysisMode.COMPATIBLE,
    val tier: AiTokenTier = AiTokenTier.ECONOMY,
    val focusSessionId: Long? = null,
    val focusRideLabel: String? = null,
    val running: Boolean = false,
    val cancelling: Boolean = false,
    val provider: AiProvider? = null,
    val traces: List<AiToolTrace> = emptyList(),
    val liveUsage: AiTokenUsage = AiTokenUsage(),
    val answer: AiAnalysisAnswer? = null,
    val error: AiAnalysisError? = null,
    val apiProblem: AiProblem? = null,
    val httpStatus: Int? = null,
    val diagnostic: String? = null,
    val requestIndex: Int = 0,
    val generatingReport: Boolean = false,
    val elapsedSeconds: Long = 0,
)

class AiAnalysisController(
    private val scope: CoroutineScope,
    private val settings: AiSettingsStore,
    private val engine: AiAnalysisEngine,
    private val skillText: suspend (AiAnalysisSkill) -> String,
    private val now: () -> Long = System::currentTimeMillis,
    private val zone: () -> String = { ZoneId.systemDefault().id },
    private val timeoutMillis: Long = 300_000,
) {
    private val mutable = MutableStateFlow(AiAnalysisUiState())
    val state = mutable.asStateFlow()
    private var job: Job? = null

    fun question(value: String) {
        if (!state.value.running) mutable.value = state.value.copy(question = value.take(2000))
    }

    fun skill(value: AiAnalysisSkill) {
        if (!state.value.running) mutable.value = state.value.copy(skill = value)
    }

    fun tier(value: AiTokenTier) {
        if (!state.value.running) mutable.value = state.value.copy(tier = value)
    }

    fun mode(value: AiAnalysisMode) {
        if (!state.value.running && state.value.mode != value) {
            val recommendedTier = if (value == AiAnalysisMode.COMPATIBLE) AiTokenTier.ECONOMY else AiTokenTier.BALANCED
            mutable.value = state.value.copy(
                mode = value,
                tier = recommendedTier,
                answer = null, traces = emptyList(), liveUsage = AiTokenUsage(),
                error = null, apiProblem = null, httpStatus = null, diagnostic = null
            )
        }
    }

    /** Pre-fills a specific ride context from History detail without auto-sending any request. */
    fun focusRide(sessionId: Long, label: String, defaultQuestion: String) {
        if (state.value.running) return
        mutable.value = state.value.copy(
            focusSessionId = sessionId,
            focusRideLabel = label,
            skill = AiAnalysisSkill.RIDE_REVIEW,
            question = defaultQuestion.take(2000),
            answer = null, traces = emptyList(), liveUsage = AiTokenUsage(),
            error = null, apiProblem = null, httpStatus = null, diagnostic = null
        )
    }

    fun clearFocus() {
        if (!state.value.running) mutable.value = state.value.copy(focusSessionId = null, focusRideLabel = null)
    }

    fun analyze(languageTag: String) {
        val current = state.value
        if (current.running || job?.isCompleted == false || current.question.isBlank()) return
        mutable.value = current.copy(
            running = true, cancelling = false, answer = null, traces = emptyList(),
            liveUsage = AiTokenUsage(), error = null, apiProblem = null, httpStatus = null,
            diagnostic = null, provider = null, requestIndex = 0, generatingReport = false, elapsedSeconds = 0
        )
        job = scope.launch {
            val start = System.nanoTime()
            val ticker = launch {
                while (isActive) {
                    delay(1000)
                    mutable.value = mutable.value.copy(elapsedSeconds = (System.nanoTime() - start) / 1_000_000_000)
                }
            }
            try {
                val preferences = try { settings.read()
                } catch (error: CancellationException) { throw error
                } catch (_: Exception) { throw AiAnalysisException(AiAnalysisError.STORAGE) }
                val configuration = preferences.configuration()
                if (!preferences.configurations.containsKey(preferences.selected) || configuration.problem() != null)
                    throw AiAnalysisException(AiAnalysisError.CONFIGURATION, configuration.problem())
                mutable.value = mutable.value.copy(provider = configuration.provider)
                val answer = withTimeout(timeoutMillis) {
                    val time = now()
                    val timezone = zone()
                    val skill = skillText(current.skill)
                    val request: (Int, Boolean) -> Unit = { index, allowTools ->
                        mutable.value = mutable.value.copy(requestIndex = index, generatingReport = !allowTools)
                    }
                    val progress: (List<AiToolTrace>) -> Unit = { traces -> mutable.value = mutable.value.copy(traces = traces) }
                    val usageUpdate: (AiTokenUsage) -> Unit = { u -> mutable.value = mutable.value.copy(liveUsage = u) }
                    when (current.mode) {
                        AiAnalysisMode.COMPATIBLE -> engine.analyzeLite(
                            config = configuration,
                            system = AiAnalysisInstructions.lite(skill, languageTag, time, timezone),
                            question = current.question.trim(),
                            skill = current.skill,
                            now = time,
                            zoneId = timezone,
                            tier = current.tier,
                            focusSessionId = current.focusSessionId,
                            onRequest = request,
                            progress = progress,
                            onUsage = usageUpdate
                        )
                        AiAnalysisMode.TOOLS -> engine.analyzeAgent(
                            config = configuration,
                            system = AiAnalysisInstructions.system(skill, languageTag, time, timezone),
                            question = current.question.trim(),
                            now = time,
                            zoneId = timezone,
                            tier = current.tier,
                            focusSessionId = current.focusSessionId,
                            onRequest = request,
                            progress = progress,
                            onUsage = usageUpdate
                        )
                    }
                }
                mutable.value = mutable.value.copy(answer = answer)
            } catch (_: TimeoutCancellationException) {
                mutable.value = mutable.value.copy(error = AiAnalysisError.TIME_LIMIT)
            } catch (error: CancellationException) {
                mutable.value = mutable.value.copy(error = AiAnalysisError.CANCELLED)
                throw error
            } catch (error: AiAnalysisException) {
                mutable.value = mutable.value.copy(error = error.reason, apiProblem = error.apiProblem,
                    httpStatus = error.httpStatus, diagnostic = error.diagnostic)
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(error = AiAnalysisError.INTERNAL)
            } finally { ticker.cancel(); mutable.value = mutable.value.copy(running = false, cancelling = false) }
        }
    }

    fun cancel() {
        if (state.value.running && !state.value.cancelling) {
            mutable.value = state.value.copy(cancelling = true)
            job?.cancel()
        }
    }

    fun clear() {
        if (!state.value.running) mutable.value = mutable.value.copy(
            answer = null, traces = emptyList(), liveUsage = AiTokenUsage(), error = null, provider = null
        )
    }
}
