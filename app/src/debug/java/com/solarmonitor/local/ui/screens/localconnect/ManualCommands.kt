package com.solarmonitor.local.ui.screens.localconnect

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.solarmonitor.local.R
import com.solarmonitor.local.data.network.DeviceDiscovery

internal fun LazyListScope.manualCommands(onSend: (ByteArray) -> Unit) {
    item { CommandSender(onSend) }
}

@Composable
private fun CommandSender(onSend: (ByteArray) -> Unit) {
    var command by remember { mutableStateOf("") }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.lc_send_command), style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.lc_hex_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val bytes = parseBytes(command)
                        if (bytes != null) {
                            onSend(bytes)
                            command = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(0.5f),
                ) { Text(stringResource(R.string.lc_send)) }
                OutlinedButton(onClick = {
                    onSend((DeviceDiscovery.HANDSHAKE + "\n").toByteArray(Charsets.US_ASCII))
                }) { Text(stringResource(R.string.lc_handshake)) }
            }
        }
    }
}

private fun parseBytes(input: String): ByteArray? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    val hexTokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (hexTokens.all { Regex("^[0-9A-Fa-f]{2}$").matches(it) }) {
        return hexTokens.map { it.toInt(16).toByte() }.toByteArray()
    }
    return trimmed.toByteArray(Charsets.US_ASCII)
}
