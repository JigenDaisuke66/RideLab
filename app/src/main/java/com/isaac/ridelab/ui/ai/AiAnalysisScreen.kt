package com.isaac.ridelab.ui.ai

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.isaac.ridelab.R
import com.isaac.ridelab.ai.analysis.*
import com.isaac.ridelab.ui.theme.RideLabCard

@Composable
internal fun AiAnalysisRoute(model: AiAnalysisViewModel, close: () -> Unit,
    settings: @Composable () -> Unit = {}) {
    val ui by model.state.collectAsState()
    val languageTag = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].toLanguageTag()
    AiAnalysisScreen(ui, model::question, model::skill, { model.analyze(languageTag) }, model::cancel,
        model::clear, close, settings, model::mode)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AiAnalysisScreen(ui: AiAnalysisUiState, question: (String) -> Unit, skill: (AiAnalysisSkill) -> Unit,
    analyze: () -> Unit, cancel: () -> Unit, clear: () -> Unit, close: () -> Unit,
    settings: @Composable () -> Unit = {}, mode: (AiAnalysisMode) -> Unit = {}) {
    var showDataInfo by rememberSaveable { mutableStateOf(false) }
    if (showDataInfo) AlertDialog(onDismissRequest = { showDataInfo = false },
        icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
        title = { Text(stringResource(R.string.ai_analysis_data_info)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(if (ui.mode == AiAnalysisMode.COMPATIBLE)
                R.string.ai_compatible_privacy else R.string.ai_analysis_privacy))
            if (ui.mode == AiAnalysisMode.COMPATIBLE) Text(stringResource(R.string.ai_compatible_scope))
            Text(stringResource(if (ui.mode == AiAnalysisMode.COMPATIBLE)
                R.string.ai_compatible_budget else R.string.ai_analysis_budget))
        } },
        confirmButton = { TextButton(onClick = { showDataInfo = false }) {
            Text(stringResource(R.string.erg_confirm))
        } })
    Scaffold(
        modifier = Modifier.fillMaxSize().imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = { Text(stringResource(R.string.ai_analysis_title), fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            settings()
            RideLabCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.ai_analysis_mode), style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { showDataInfo = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.heightIn(min = 32.dp)) {
                            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.ai_analysis_data_info), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    AnalysisModePicker(ui.mode, !ui.running, mode)
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    SkillPicker(ui.skill, !ui.running, skill)
                    Text(stringResource(skillDescription(ui.skill)), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        ui.question, question, enabled = !ui.running, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        label = { Text(stringResource(R.string.ai_analysis_question)) },
                        placeholder = { Text(stringResource(R.string.ai_analysis_example)) },
                        minLines = 2, maxLines = 5
                    )
                    if (ui.running) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(if (ui.cancelling) stringResource(R.string.ai_analysis_cancelling)
                            else if (ui.mode == AiAnalysisMode.COMPATIBLE && ui.requestIndex == 0) stringResource(R.string.ai_compatible_running)
                            else if (ui.mode == AiAnalysisMode.COMPATIBLE) stringResource(R.string.ai_compatible_report_wait, ui.elapsedSeconds)
                            else if (ui.requestIndex == 0) stringResource(R.string.ai_analysis_running)
                            else stringResource(if (ui.generatingReport) R.string.ai_analysis_report_wait else R.string.ai_analysis_model_wait,
                                ui.requestIndex, ui.elapsedSeconds),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = cancel, enabled = !ui.cancelling,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) {
                            Text(stringResource(R.string.ai_analysis_stop))
                        }
                    } else Button(
                        onClick = analyze, enabled = ui.question.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.ai_analysis_start), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            ui.provider?.let { Text(stringResource(R.string.ai_analysis_provider, stringResource(providerTitle(it))),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            ui.error?.let { error ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val requestTimedOut = error == AiAnalysisError.API && ui.apiProblem == com.isaac.ridelab.ai.AiProblem.TIMEOUT
                        Text(if (requestTimedOut) stringResource(R.string.ai_analysis_request_timeout, ui.requestIndex)
                            else stringResource(analysisError(error)), color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium)
                        ui.apiProblem?.takeIf { !requestTimedOut }?.let { Text(stringResource(problemTitle(it)), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                        ui.httpStatus?.let { Text(stringResource(R.string.ai_http_status, it), style = MaterialTheme.typography.bodySmall) }
                        ui.diagnostic?.let { Text(stringResource(R.string.ai_error_detail, it),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
            ui.answer?.let { answer ->
                answer.basis?.let { basis ->
                    Text(stringResource(R.string.ai_history_basis, basis.rides, basis.recent, basis.ftpChanges),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RideLabCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.ai_analysis_report), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    SelectionContainer { Text(answer.text, style = MaterialTheme.typography.bodyLarge) }
                }
                val usage = answer.usage
                Text(if (usage.input != null && usage.output != null)
                    stringResource(R.string.ai_analysis_tokens, usage.input, usage.output, answer.requests)
                    else stringResource(R.string.ai_analysis_tokens_unknown, answer.requests),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (ui.traces.isNotEmpty()) QueryTraces(ui.traces, ui.mode)
            if (ui.answer != null || ui.error != null || ui.traces.isNotEmpty()) TextButton(onClick = clear, enabled = !ui.running) {
                Text(stringResource(R.string.ai_analysis_clear))
            }
        }
    }
}

@Composable
private fun AnalysisModePicker(selected: AiAnalysisMode, enabled: Boolean, select: (AiAnalysisMode) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        AiAnalysisMode.entries.forEachIndexed { index, option ->
            SegmentedButton(selected == option, { select(option) },
                shape = SegmentedButtonDefaults.itemShape(index, AiAnalysisMode.entries.size),
                enabled = enabled, modifier = Modifier.weight(1f),
                label = { Text(stringResource(if (option == AiAnalysisMode.COMPATIBLE)
                    R.string.ai_mode_compatible else R.string.ai_mode_tools)) })
        }
    }
}

@Composable
private fun SkillPicker(selected: AiAnalysisSkill, enabled: Boolean, select: (AiAnalysisSkill) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 1.dp)) {
        items(AiAnalysisSkill.entries.size) { index ->
            val option = AiAnalysisSkill.entries[index]
            SuggestionChip(onClick = { select(option) }, enabled = enabled,
                label = { Text(stringResource(skillTitle(option))) },
                colors = SuggestionChipDefaults.suggestionChipColors(
                    containerColor = if (selected == option) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerLowest))
        }
    }
}

@Composable
private fun QueryTraces(traces: List<AiToolTrace>, mode: AiAnalysisMode) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = { expanded = !expanded }) { Text(stringResource(
            if (mode == AiAnalysisMode.COMPATIBLE) R.string.ai_compatible_evidence else R.string.ai_analysis_queries, traces.size)) }
        if (expanded) traces.forEachIndexed { index, trace ->
            RideLabCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.ai_analysis_query_number, index + 1,
                    stringResource(if (trace.name == "query_sql") R.string.ai_analysis_sql else R.string.ai_analysis_metrics)))
                SelectionContainer { Text(trace.arguments, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
                trace.returnedRows?.let { Text(stringResource(R.string.ai_analysis_rows, it), style = MaterialTheme.typography.bodySmall) }
                if (trace.cached) Text(stringResource(R.string.ai_analysis_cached), style = MaterialTheme.typography.bodySmall)
                if (trace.truncated) Text(stringResource(R.string.ai_analysis_truncated), color = MaterialTheme.colorScheme.error)
                trace.error?.let { Text(stringResource(R.string.ai_analysis_query_error, it), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

internal fun skillTitle(skill: AiAnalysisSkill) = when (skill) {
    AiAnalysisSkill.RIDE_REVIEW -> R.string.ai_skill_review
    AiAnalysisSkill.ENDURANCE -> R.string.ai_skill_endurance
    AiAnalysisSkill.FTP_EVIDENCE -> R.string.ai_skill_ftp
    AiAnalysisSkill.TRAINING_TRENDS -> R.string.ai_skill_trends
}
private fun skillDescription(skill: AiAnalysisSkill) = when (skill) {
    AiAnalysisSkill.RIDE_REVIEW -> R.string.ai_skill_review_hint
    AiAnalysisSkill.ENDURANCE -> R.string.ai_skill_endurance_hint
    AiAnalysisSkill.FTP_EVIDENCE -> R.string.ai_skill_ftp_hint
    AiAnalysisSkill.TRAINING_TRENDS -> R.string.ai_skill_trends_hint
}
private fun analysisError(error: AiAnalysisError) = when (error) {
    AiAnalysisError.CONFIGURATION -> R.string.ai_analysis_config_error
    AiAnalysisError.API -> R.string.ai_analysis_api_error
    AiAnalysisError.OUTPUT_LIMIT -> R.string.ai_analysis_output_limit
    AiAnalysisError.BUDGET -> R.string.ai_analysis_budget_error
    AiAnalysisError.NO_EVIDENCE -> R.string.ai_analysis_no_evidence
    AiAnalysisError.STORAGE -> R.string.ai_error_storage
    AiAnalysisError.CANCELLED -> R.string.ai_analysis_cancelled
    AiAnalysisError.TIME_LIMIT -> R.string.ai_analysis_time_limit
    AiAnalysisError.INTERNAL -> R.string.ai_analysis_internal
}
