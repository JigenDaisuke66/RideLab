package com.isaac.ridelab.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.isaac.ridelab.R

@Composable
fun SettingsScreen(state: FtpState, onSave: (Int?) -> Unit, onClose: () -> Unit) {
    var text by rememberSaveable(state.loaded, state.ftp) { mutableStateOf(state.ftp?.toString() ?: "") }
    val value = text.toIntOrNull()
    val valid = text.isBlank() || value != null && value in 50..500
    AlertDialog(onDismissRequest = onClose,
        title = { Text(stringResource(R.string.ftp_settings), fontWeight = FontWeight.SemiBold) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.ftp_help), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                label = { Text(stringResource(R.string.ftp_label)) }, isError = !valid,
                suffix = { Text(stringResource(R.string.ui_watts)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            if (!valid) Text(stringResource(R.string.ftp_invalid), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error)
            if (state.failed) Text(stringResource(R.string.ftp_error), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error)
        } },
        confirmButton = { FilledTonalButton(enabled = state.loaded && valid, onClick = { onSave(value) }) { Text(stringResource(R.string.ftp_save)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.history_back)) } })
}
