package com.solarmonitor.local.ui.screens.deviceconfig

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.solarmonitor.local.R
import com.solarmonitor.local.data.local.Equipment
import com.solarmonitor.local.data.realtime.DeviceLive
import com.solarmonitor.local.ui.components.DetailPlaceholder
import com.solarmonitor.local.ui.components.SolarMotion
import com.solarmonitor.local.ui.components.SectionHeader
import com.solarmonitor.local.ui.components.StatusDot
import com.solarmonitor.local.ui.components.rememberAnimatedPower
import com.solarmonitor.local.ui.format.formatFrequency
import com.solarmonitor.local.ui.format.formatPower
import com.solarmonitor.local.ui.format.formatTemp
import com.solarmonitor.local.ui.format.formatVoltage
import com.solarmonitor.local.ui.screens.DetailState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceConfigScreen(
    equipmentId: Long,
    onBack: () -> Unit,
    viewModel: DeviceConfigViewModel = viewModel(
        key = "device_config_$equipmentId",
        factory = DeviceConfigViewModel.factory(equipmentId),
    ),
) {
    val equipmentState = viewModel.equipment.collectAsStateWithLifecycle().value
    val device = equipmentState.item
    val live by viewModel.live.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = device?.alias?.ifBlank { device.serial } ?: stringResource(R.string.dcfg_title_fallback),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        if (device == null) {
            DetailPlaceholder(
                loading = equipmentState == DetailState.Loading,
                missingMessage = stringResource(R.string.dcfg_not_found),
                onBack = onBack,
                modifier = Modifier.fillMaxSize().padding(padding),
            )
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                DeviceHeaderCard(device, live)
            }
            item {
                LiveMetricsCard(live)
            }
        }
    }
}

@Composable
private fun DeviceHeaderCard(
    device: Equipment,
    live: DeviceLive?,
) {
    val connected = live?.connected ?: false
    val producing = live?.producing == true
    val containerColor by animateColorAsState(
        targetValue = if (producing) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(SolarMotion.Medium, easing = SolarMotion.EasingStandard),
        label = "deviceContainer",
    )
    val animatedPower = rememberAnimatedPower(live?.powerW ?: 0.0)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = device.alias.ifBlank { device.serial },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(
                            device.serial.takeIf { device.alias.isNotBlank() },
                            device.model.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusDot(
                    color = if (producing) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    pulsing = producing,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when {
                        !connected -> stringResource(R.string.status_offline)
                        producing -> stringResource(R.string.status_producing)
                        else -> stringResource(R.string.status_idle)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (producing) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = formatPower(animatedPower.toDouble()),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = if (producing) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (live?.panels?.isNotEmpty() == true) {
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    live.panels.forEach { panel ->
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.panel_number, panel.index),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (producing) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Text(
                                text = formatPower(panel.powerW),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (producing) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Text(
                                text = stringResource(
                                    R.string.panel_dc, formatTemp(panel.temperatureC), formatVoltage(panel.dcVoltage),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (producing) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveMetricsCard(live: DeviceLive?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp)) {
            SectionHeader(title = stringResource(R.string.dcfg_live_metrics))
            if (live?.fromRealModule != true || live.panels.isEmpty()) {
                Text(
                    text = stringResource(R.string.dcfg_no_live_data),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                live.panels.forEach { panel ->
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.panel_number, panel.index),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            StatusDot(
                                color = if (panel.powerW >= 10.0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        MetricRow(Metric(stringResource(R.string.dcfg_ac_power), formatPower(panel.powerW)))
                        MetricRow(Metric(stringResource(R.string.dcfg_dc_voltage), formatVoltage(panel.dcVoltage)))
                        MetricRow(Metric(stringResource(R.string.dcfg_temperature), formatTemp(panel.temperatureC)))
                        MetricRow(Metric(stringResource(R.string.dcfg_ac_voltage), formatVoltage(panel.acVoltage)))
                        MetricRow(Metric(stringResource(R.string.dcfg_frequency), formatFrequency(panel.frequencyHz)))
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

private data class Metric(val label: String, val value: String)

@Composable
private fun MetricRow(metric: Metric) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = metric.label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = metric.value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
