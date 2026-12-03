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
import com.isaac.ridelab.analytics.BodyWeight

@Composable
internal fun WeightDialog(state: FtpState, save: (Double?) -> Unit, close: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(state.weightKg?.toString() ?: "") }
    val parsed = BodyWeight.parse(text)
    val valid = text.isBlank() || parsed != null
    AlertDialog(onDismissRequest = close,
        title = { Text(stringResource(R.string.body_weight), fontWeight = FontWeight.SemiBold) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.weight_help), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = !valid,
                label = { Text(stringResource(R.string.body_weight)) })
            if (!valid) Text(stringResource(R.string.weight_invalid), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error)
            if (state.failed) Text(stringResource(R.string.weight_error), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error)
        } },
        confirmButton = { FilledTonalButton(enabled = state.loaded && valid, onClick = { save(parsed) }) { Text(stringResource(R.string.ftp_save)) } },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.erg_cancel)) } })
}
