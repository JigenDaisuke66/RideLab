package com.isaac.ridelab

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.isaac.ridelab.ui.ai.*
import com.isaac.ridelab.ui.screen.AppNavigationBar
import com.isaac.ridelab.ui.screen.Destination
import com.isaac.ridelab.ui.theme.RideLabTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class AiAnalysisUiTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun compatibilityModeAndScopeAreVisibleAndSwitchingDoesNotStartAnalysis() {
        var requests = 0
        var selection: com.isaac.ridelab.ai.analysis.AiAnalysisMode? = null
        compose.setContent { RideLabTheme {
            AiAnalysisScreen(AiAnalysisUiState(question = "q"), {}, {}, { requests++ }, {}, {}, {}, mode = { selection = it })
        } }
        compose.onNodeWithText(context.getString(R.string.ai_mode_compatible)).assertIsSelected()
        compose.onNodeWithText(context.getString(R.string.ai_analysis_data_info)).performClick()
        compose.onNodeWithText(context.getString(R.string.ai_compatible_scope)).assertExists()
        compose.onNodeWithText(context.getString(R.string.erg_confirm)).performClick()
        compose.onNodeWithText(context.getString(R.string.ai_mode_tools)).performClick()
        compose.runOnIdle {
            assertEquals(com.isaac.ridelab.ai.analysis.AiAnalysisMode.TOOLS, selection)
            assertEquals(0, requests)
        }
    }
    @Test fun completedSummaryShowsActualCountsWithoutStartingAnotherRequest() {
        var requests = 0
        val answer = com.isaac.ridelab.ai.analysis.AiAnalysisAnswer("Synthetic report", emptyList(),
            com.isaac.ridelab.ai.analysis.AiTokenUsage(), 1,
            com.isaac.ridelab.ai.analysis.AiSummaryBasis(130, 12, 2, null, null))
        compose.setContent { RideLabTheme {
            AiAnalysisScreen(AiAnalysisUiState(answer = answer), {}, {}, { requests++ }, {}, {}, {})
        } }
        compose.onNodeWithText(context.getString(R.string.ai_history_basis, 130, 12, 2)).performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, requests) }
    }
    @Test fun bottomNavigationSelectsAiOnceAndReflectsSelection() {
        val selections = mutableListOf<Destination>()
        compose.setContent { RideLabTheme { AppNavigationBar(Destination.AI, selections::add) } }
        compose.onNodeWithText(context.getString(R.string.ui_ai)).assertIsSelected().performClick()
        compose.runOnIdle { assertEquals(listOf(Destination.AI), selections) }
        compose.onNodeWithText(context.getString(R.string.ftp_settings)).assertIsNotSelected()
    }
    @Test fun topLevelPageRendersSettingsWithoutBackButtonOrStartingAnalysis() {
        var requests = 0
        var backs = 0
        compose.setContent { RideLabTheme {
            AiAnalysisScreen(AiAnalysisUiState(question = "q"), {}, {}, { requests++ }, {}, {}, { backs++ },
                settings = { AiSettingsCard(AiSettingsUiState(), {}, {}, {}, {}) })
        } }
        compose.onNodeWithText(context.getString(R.string.ai_title)).assertExists()
        compose.onNodeWithContentDescription(context.getString(R.string.ai_close)).assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, backs); assertEquals(0, requests) }
    }
    @Test fun openingDoesNotAnalyzeAndExplicitStartDispatchesOnce() {
        var requests = 0
        compose.setContent { RideLabTheme {
            AiAnalysisScreen(AiAnalysisUiState(question = "Review my last ride"), {}, {}, { requests++ }, {}, {}, {})
        } }
        compose.runOnIdle { assertEquals(0, requests) }
        compose.onNodeWithText(context.getString(R.string.ai_analysis_start)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, requests) }
    }
    @Test fun runningStateOffersStopRatherThanACompetingStart() {
        var stops = 0
        compose.setContent { RideLabTheme {
            AiAnalysisScreen(AiAnalysisUiState(question = "q", running = true), {}, {}, {}, { stops++ }, {}, {})
        } }
        compose.onNodeWithText(context.getString(R.string.ai_analysis_start)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.ai_analysis_stop)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, stops) }
    }
    @Test fun socketTimeoutIsNotLabeledAsUnsupportedToolCalling() {
        compose.setContent { RideLabTheme {
            AiAnalysisScreen(AiAnalysisUiState(error = com.isaac.ridelab.ai.analysis.AiAnalysisError.API,
                apiProblem = com.isaac.ridelab.ai.AiProblem.TIMEOUT, requestIndex = 4), {}, {}, {}, {}, {}, {})
        } }
        compose.onNodeWithText(context.getString(R.string.ai_analysis_request_timeout, 4)).performScrollTo().assertExists()
        compose.onNodeWithText(context.getString(R.string.ai_analysis_api_error)).assertDoesNotExist()
    }
}
