package com.solarmonitor.local.ui.screens.localconnect

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.solarmonitor.local.R
import com.solarmonitor.local.data.network.LocalFrame
import com.solarmonitor.local.data.protocol.LiveValue
import com.solarmonitor.local.data.protocol.ModbusRealtime
import com.solarmonitor.local.data.realtime.MonitoringStatus
import com.solarmonitor.local.ui.components.SectionHeader
import com.solarmonitor.local.ui.components.rememberLocalNetworkPermissionGate
import com.solarmonitor.local.ui.format.message
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalConnectScreen(
    onBack: () -> Unit,
    viewModel: LocalConnectViewModel = viewModel(factory = LocalConnectViewModel.factory()),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val withLocalNetworkPermission = rememberLocalNetworkPermissionGate(
        onDenied = viewModel::localNetworkPermissionDenied,
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.lc_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                GuideCard(
                    state.status.message(),
                    state.scanning,
                    canStop = state.scanning || state.streaming || state.reconnecting ||
                        state.status == MonitoringStatus.WaitingForWifi,
                    onScan = { withLocalNetworkPermission(viewModel::scan) },
                    onStop = viewModel::stop,
                )
            }
            item {
                SectionHeader(title = stringResource(R.string.lc_discovered))
            }
            if (state.devices.isEmpty()) {
                item {
                    Text(
                        text = if (state.scanning) stringResource(R.string.lc_scanning) else stringResource(R.string.lc_no_module),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(state.devices, key = { "${it.ip}|${it.raw}" }) { device ->
                    DiscoveredDeviceCard(
                        device = device,
                        streaming = state.streaming && state.connectedIp == device.ip,
                        canConnect = !state.streaming && device.ip != null,
                        autoPolling = state.autoPolling,
                        onConnect = { withLocalNetworkPermission { viewModel.start(device) } },
                        onPoll = { withLocalNetworkPermission { viewModel.pollLive(device) } },
                        onToggleAutoPoll = {
                            withLocalNetworkPermission { viewModel.toggleAutoPoll(device) }
                        },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            item {
                SectionHeader(title = stringResource(R.string.lc_raw_log))
            }
            if (state.latestLive.isNotEmpty()) {
                item {
                    // Rendered directly (no always-true enter animation) so
                    // returning via back-press doesn't replay a fade/expand
                    // on top of the screen-pop transition.
                    LiveSummaryCard(values = state.latestLive)
                }
            }
            if (state.streaming || state.frames.isNotEmpty()) {
                item {
                    val clipboard = LocalClipboard.current
                    val scope = rememberCoroutineScope()
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.streaming) {
                            OutlinedButton(onClick = { viewModel.setRecording(!state.recording) }) {
                                Text(stringResource(if (state.recording) R.string.lc_stop_recording else R.string.lc_record))
                            }
                        }
                        OutlinedButton(enabled = state.frames.isNotEmpty(), onClick = {
                            val text = state.frames.joinToString("\n") { frame ->
                                "${frame.channel}/${frame.direction} ${frame.hex}"
                            }
                            scope.launch {
                                clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText("log", text)))
                            }
                        }) { Text(stringResource(R.string.lc_copy_log)) }
                    }
                }
            }
            if (state.capturePath.isNotBlank()) {
                item {
                    Text(
                        text = stringResource(R.string.lc_recording_file, state.capturePath),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (state.streaming) {
                manualCommands { bytes -> withLocalNetworkPermission { viewModel.sendCommand(bytes) } }
            }
            items(state.frames) { frame ->
                FrameRow(frame = frame, deviceIds = state.devices.mapNotNull { it.id }.toSet())
            }
        }
    }
}

@Composable
private fun GuideCard(
    status: String,
    scanning: Boolean,
    canStop: Boolean,
    onScan: () -> Unit,
    onStop: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.lc_guide),
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onScan, enabled = !scanning) {
                    if (scanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.width(20.dp).height(20.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(stringResource(if (scanning) R.string.lc_scanning else R.string.lc_scan))
                }
                if (canStop) {
                    OutlinedButton(onClick = onStop) { Text(stringResource(R.string.lc_stop_monitoring)) }
                }
            }
            if (status.isNotBlank()) {
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun LiveValue.summary(): String = stringResource(
    R.string.lc_live_value, uid, dcVoltage, acPower, totalEnergy, temperatureC.roundToInt(),
)

@Composable
private fun LiveSummaryCard(values: List<LiveValue>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(stringResource(R.string.lc_decoded), style = MaterialTheme.typography.titleSmall)
            values.forEach { v ->
                Text(
                    text = v.summary(),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            }
        }
    }
}

@Composable
private fun DiscoveredDeviceCard(
    device: com.solarmonitor.local.data.network.DiscoveredDevice,
    streaming: Boolean,
    canConnect: Boolean,
    autoPolling: Boolean,
    onConnect: () -> Unit,
    onPoll: () -> Unit,
    onToggleAutoPoll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.lc_device, device.id ?: "—", device.ip ?: "—"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.lc_reply, device.mac ?: "—", device.raw),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                overflow = TextOverflow.Ellipsis,
            )
            FilledTonalButton(onClick = onConnect, enabled = canConnect) {
                Text(stringResource(if (streaming) R.string.lc_streaming else R.string.overview_connect))
            }
            if (streaming) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onPoll, enabled = device.id != null) {
                        Text(stringResource(R.string.lc_poll_live))
                    }
                    FilledTonalButton(
                        onClick = onToggleAutoPoll,
                        enabled = device.id != null,
                    ) {
                        Text(if (autoPolling) stringResource(R.string.lc_autopoll_stop) else stringResource(R.string.lc_autopoll_start))
                    }
                }
            }
        }
    }
}

@Composable
private fun FrameRow(frame: LocalFrame, deviceIds: Set<String>) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = frame.direction,
            modifier = Modifier.width(64.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (frame.direction == "TX") MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.tertiary,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = frame.hex,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            )
            Text(
                text = frame.ascii,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (frame.direction == "RX") {
                val live = ModbusRealtime.decode(frame.bytes)
                    .filter { deviceIds.isEmpty() || it.uid in deviceIds }
                if (live.isNotEmpty()) {
                    val values = live.map { it.summary() }
                    Text(
                        text = stringResource(R.string.lc_decoded_frame, values.joinToString("  ")),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
