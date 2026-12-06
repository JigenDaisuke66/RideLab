package com.isaac.ridelab.ui.ai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.isaac.ridelab.R
import com.isaac.ridelab.ai.*
import com.isaac.ridelab.ui.theme.RideLabCard
import com.isaac.ridelab.ui.theme.StatusPill

@Composable
internal fun AiSettingsRoute(model: AiSettingsViewModel) {
    val ui by model.state.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AiSettingsCard(ui, model::edit, model::save, model::test, model::forget)
    }
}

/** Presentation only. Draft secrets stay in ViewModel memory, never rememberSaveable/Bundle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AiSettingsCard(ui: AiSettingsUiState, edit: (AiSettingsAction) -> Unit,
    save: () -> Unit, test: (String) -> Unit, forget: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var confirmForget by rememberSaveable { mutableStateOf(false) }
    val prompt = stringResource(R.string.ai_probe_prompt)
    val configured = ui.saved && ui.configuration.problem() == null && !ui.storageFailed
    val providerName = stringResource(providerTitle(ui.configuration.provider))
    val modelSummary = ui.configuration.model.trim().takeIf { it.isNotEmpty() }?.let { "$providerName · $it" } ?: providerName

    RideLabCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { open = true }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Rounded.Tune, contentDescription = null,
                tint = if (configured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.ai_title), style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold)
                    StatusPill(stringResource(if (configured) R.string.ai_saved else R.string.ai_unsaved), active = configured)
                }
                Text(
                    modelSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
        }
    }

    if (open) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { open = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.ai_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    StatusPill(stringResource(if (ui.saved) R.string.ai_saved else R.string.ai_unsaved), active = ui.saved)
                }
                Text(stringResource(R.string.ai_scope), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)

                val enabled = !ui.busy && !ui.storageFailed
                AiProviderPicker(ui.configuration.provider, enabled) { edit(AiSettingsAction.Provider(it)) }
                if (ui.configuration.provider == AiProvider.KIMI) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(ui.configuration.baseUrl.trimEnd('/') == KimiRegion.INTERNATIONAL.baseUrl,
                            { edit(AiSettingsAction.Endpoint(KimiRegion.INTERNATIONAL.baseUrl)) }, enabled = enabled,
                            label = { Text(stringResource(R.string.ai_kimi_ai)) })
                        FilterChip(ui.configuration.baseUrl.trimEnd('/') == KimiRegion.CHINA.baseUrl,
                            { edit(AiSettingsAction.Endpoint(KimiRegion.CHINA.baseUrl)) }, enabled = enabled,
                            label = { Text(stringResource(R.string.ai_kimi_cn)) })
                    }
                    Text(stringResource(R.string.ai_kimi_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(ui.configuration.baseUrl, { edit(AiSettingsAction.Endpoint(it)) },
                    label = { Text(stringResource(R.string.ai_endpoint)) }, enabled = enabled,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    shape = RoundedCornerShape(14.dp), singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.ai_endpoint_hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(ui.configuration.model, { edit(AiSettingsAction.Model(it)) },
                    label = { Text(stringResource(R.string.ai_model)) }, enabled = enabled,
                    shape = RoundedCornerShape(14.dp), singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.ai_model_hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(ui.configuration.apiKey, { edit(AiSettingsAction.Key(it)) },
                    label = { Text(stringResource(if (ui.configuration.provider.requiresKey) R.string.ai_key else R.string.ai_key_optional)) },
                    enabled = enabled, shape = RoundedCornerShape(14.dp), singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                if (ui.configuration.provider.permitsLocalHttp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.ai_local_http), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(ui.configuration.allowLocalHttp, { edit(AiSettingsAction.LocalHttp(it)) }, enabled = enabled)
                    }
                    Text(stringResource(R.string.ai_local_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(stringResource(R.string.ai_privacy), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!ui.busy && !ui.storageFailed) ui.configuration.problem()?.let {
                    Text(stringResource(problemTitle(it)), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                }
                if (ui.busy) Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(when (ui.operation) {
                        AiSettingsOperation.TESTING -> R.string.ai_testing
                        AiSettingsOperation.SAVING -> R.string.ai_saving
                        else -> R.string.history_loading
                    }))
                }
                ui.result?.let { result ->
                    Text(stringResource(problemTitle(result.problem)),
                        color = if (result.problem == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium)
                    if (result.problem != null) result.httpStatus?.let {
                        Text(stringResource(R.string.ai_http_status, it), style = MaterialTheme.typography.bodySmall)
                    }
                    if (result.models.isNotEmpty()) Text(stringResource(R.string.ai_models_found,
                        result.models.take(20).joinToString(", ")), style = MaterialTheme.typography.bodySmall)
                    result.reply?.let { reply ->
                        Text(stringResource(R.string.ai_probe_reply), style = MaterialTheme.typography.labelLarge)
                        SelectionContainer { Text(reply, style = MaterialTheme.typography.bodyMedium) }
                    }
                    result.diagnostic?.let { Text(stringResource(R.string.ai_error_detail, it),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { test(prompt) },
                        enabled = enabled && ui.configuration.problem() == null,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(stringResource(R.string.ai_test)) }
                    Button(
                        onClick = save,
                        enabled = !ui.busy && !ui.storageFailed && ui.configuration.problem() == null,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(stringResource(R.string.ai_save), fontWeight = FontWeight.SemiBold) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { confirmForget = true }, enabled = !ui.busy) {
                        Text(stringResource(if (ui.storageFailed) R.string.ai_reset else R.string.ai_forget),
                            color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { open = false }) { Text(stringResource(R.string.ai_close)) }
                }
            }
        }
    }

    if (confirmForget) AlertDialog(onDismissRequest = { confirmForget = false },
        title = { Text(stringResource(if (ui.storageFailed) R.string.ai_reset else R.string.ai_forget)) },
        text = { Text(stringResource(if (ui.storageFailed) R.string.ai_reset_hint else R.string.ai_forget_hint)) },
        confirmButton = { TextButton(onClick = { confirmForget = false; forget() }) { Text(stringResource(R.string.erg_confirm)) } },
        dismissButton = { TextButton(onClick = { confirmForget = false }) { Text(stringResource(R.string.erg_cancel)) } })
}

@Composable
private fun AiProviderPicker(provider: AiProvider, enabled: Boolean, select: (AiProvider) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled, modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)) {
            Text(stringResource(providerTitle(provider)), modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded && enabled, { expanded = false }, modifier = Modifier.heightIn(max = 280.dp)) {
            AiProvider.entries.forEach { item ->
                DropdownMenuItem(text = { Text(stringResource(providerTitle(item))) },
                    onClick = { expanded = false; select(item) })
            }
        }
    }
}

internal fun providerTitle(provider: AiProvider): Int = when (provider) {
    AiProvider.OPENAI -> R.string.ai_provider_openai
    AiProvider.ANTHROPIC -> R.string.ai_provider_anthropic
    AiProvider.GEMINI -> R.string.ai_provider_gemini
    AiProvider.DEEPSEEK -> R.string.ai_provider_deepseek
    AiProvider.QWEN -> R.string.ai_provider_qwen
    AiProvider.KIMI -> R.string.ai_provider_kimi
    AiProvider.GLM -> R.string.ai_provider_glm
    AiProvider.SILICONFLOW -> R.string.ai_provider_siliconflow
    AiProvider.OPENROUTER -> R.string.ai_provider_openrouter
    AiProvider.OLLAMA -> R.string.ai_provider_ollama
    AiProvider.LM_STUDIO -> R.string.ai_provider_lmstudio
    AiProvider.CUSTOM -> R.string.ai_provider_custom
}

internal fun problemTitle(problem: AiProblem?): Int = when (problem) {
    null -> R.string.ai_test_success
    AiProblem.URL -> R.string.ai_error_url
    AiProblem.LOCAL_HTTP -> R.string.ai_error_local
    AiProblem.MODEL -> R.string.ai_error_model
    AiProblem.KEY -> R.string.ai_error_key
    AiProblem.STORAGE -> R.string.ai_error_storage
    AiProblem.NETWORK -> R.string.ai_error_network
    AiProblem.TIMEOUT -> R.string.ai_error_timeout
    AiProblem.AUTH -> R.string.ai_error_auth
    AiProblem.RATE_LIMIT -> R.string.ai_error_rate
    AiProblem.HTTP -> R.string.ai_error_http
    AiProblem.RESPONSE -> R.string.ai_error_response
    AiProblem.CLEARTEXT -> R.string.ai_error_cleartext
    AiProblem.CONNECTION_REFUSED -> R.string.ai_error_refused
    AiProblem.MODEL_NOT_FOUND -> R.string.ai_error_model_missing
    AiProblem.JSON -> R.string.ai_error_json
    AiProblem.OUTPUT_LIMIT -> R.string.ai_error_output_limit
    AiProblem.EMPTY_RESPONSE -> R.string.ai_error_empty
    AiProblem.REASONING_ONLY -> R.string.ai_error_reasoning_only
}
