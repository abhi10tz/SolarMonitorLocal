package com.solarmonitor.local.ui.screens.plantdetail

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.solarmonitor.local.R
import com.solarmonitor.local.data.local.Equipment
import com.solarmonitor.local.data.realtime.PanelReading
import com.solarmonitor.local.ui.components.ChartCard
import com.solarmonitor.local.ui.components.DetailPlaceholder
import com.solarmonitor.local.ui.components.SolarMotion
import com.solarmonitor.local.ui.components.PowerLineChart
import com.solarmonitor.local.ui.components.SectionHeader
import com.solarmonitor.local.ui.components.StatCard
import com.solarmonitor.local.ui.components.StatusDot
import com.solarmonitor.local.ui.components.listEntrance
import com.solarmonitor.local.ui.components.rememberAnimatedPower
import com.solarmonitor.local.ui.components.rememberLocalNetworkPermissionGate
import com.solarmonitor.local.ui.format.formatPower
import com.solarmonitor.local.ui.format.formatRatedKw
import com.solarmonitor.local.ui.format.formatTemp
import com.solarmonitor.local.ui.format.formatVoltage
import com.solarmonitor.local.ui.screens.DetailState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlantDetailScreen(
    plantId: Long,
    onBack: () -> Unit,
    onEditPlant: () -> Unit,
    onAddEquipment: () -> Unit,
    onOpenEquipment: (Long) -> Unit,
    onEditEquipment: (Long) -> Unit,
    viewModel: PlantDetailViewModel = viewModel(
        key = "plant_detail_$plantId",
        factory = PlantDetailViewModel.factory(plantId),
    ),
) {
    val uiState = viewModel.uiState.collectAsStateWithLifecycle().value
    val ui = uiState.item
    val history by viewModel.history.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val withLocalNetworkPermission = rememberLocalNetworkPermissionGate(
        onDenied = viewModel::localNetworkPermissionDenied,
    )

    var pendingDelete by remember { mutableStateOf<Equipment?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = ui?.plant?.name ?: stringResource(R.string.detail_title_fallback),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = { withLocalNetworkPermission(viewModel::refresh) },
                        enabled = ui != null && !refreshing,
                    ) {
                        AnimatedContent(
                            targetState = refreshing,
                            transitionSpec = {
                                (fadeIn(tween(SolarMotion.Fade)) + scaleIn(
                                    initialScale = 0.7f,
                                    animationSpec = tween(SolarMotion.Fade),
                                )) togetherWith (fadeOut(tween(SolarMotion.Fade)) + scaleOut(
                                    targetScale = 0.7f,
                                    animationSpec = tween(SolarMotion.Fade),
                                ))
                            },
                            label = "refreshSwap",
                        ) { isRefreshing ->
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                            }
                        }
                    }
                    IconButton(onClick = onEditPlant, enabled = ui != null) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.detail_edit_plant))
                    }
                },
            )
        },
    ) { padding ->
        if (ui == null) {
            DetailPlaceholder(
                loading = uiState == DetailState.Loading,
                missingMessage = stringResource(R.string.detail_not_found),
                onBack = onBack,
                modifier = Modifier.fillMaxSize().padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item { LiveHero(ui) }

                item { PlantSummaryStats(ui) }

                item {
                    ChartCard(title = stringResource(R.string.detail_realtime_power)) {
                        PowerLineChart(points = history, maxPowerW = (ui.plant.ratedPowerKw * 1000).takeIf { it > 0 } ?: 1000.0)
                        AnimatedVisibility(
                            visible = ui.devices.isNotEmpty() && history.isEmpty(),
                            enter = fadeIn(tween(SolarMotion.Fade)) + expandVertically(
                                animationSpec = tween(SolarMotion.Medium, easing = SolarMotion.EasingEmphasized),
                            ),
                            exit = fadeOut(tween(SolarMotion.Fast)),
                        ) {
                            Column {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (refreshing) stringResource(R.string.detail_scanning_module) else stringResource(R.string.detail_waiting_module),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = pluralStringResource(
                            R.plurals.detail_device_count,
                            ui.devices.size,
                            ui.devices.size,
                        ),
                        actionLabel = stringResource(R.string.action_add),
                        action = onAddEquipment,
                    )
                }

                if (ui.devices.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.detail_no_devices),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        )
                    }
                } else {
                    itemsIndexed(ui.devices, key = { _, it -> it.equipment.id }) { index, row ->
                        EquipmentRow(
                            row = row,
                            onOpen = { onOpenEquipment(row.equipment.id) },
                            onEdit = { onEditEquipment(row.equipment.id) },
                            onRemove = { pendingDelete = row.equipment },
                            modifier = Modifier
                                .animateItem()
                                .listEntrance(index),
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { equipment ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.detail_remove_device_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.detail_remove_device_message,
                        equipment.alias.ifBlank { equipment.serial },
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteEquipment(equipment)
                        pendingDelete = null
                    },
                ) {
                    Text(stringResource(R.string.action_remove), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun PlantSummaryStats(ui: PlantDetailUi) {
    val ratedValue = if (ui.plant.ratedPowerKw > 0) formatRatedKw(ui.plant.ratedPowerKw) else "—"
    StatCard(
        label = stringResource(R.string.label_rated),
        value = ratedValue,
        unit = "kW",
        accent = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.animateContentSize(),
    )
}

@Composable
private fun LiveHero(ui: PlantDetailUi) {
    val producing = ui.producing
    val targetContainer = if (producing) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val containerColor by androidx.compose.animation.animateColorAsState(
        targetValue = targetContainer,
        animationSpec = tween(SolarMotion.Medium, easing = SolarMotion.EasingStandard),
        label = "heroContainer",
    )
    val targetOnContainer = if (producing) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val onContainer by androidx.compose.animation.animateColorAsState(
        targetValue = targetOnContainer,
        animationSpec = tween(SolarMotion.Medium, easing = SolarMotion.EasingStandard),
        label = "heroOnContainer",
    )
    val animatedPower = rememberAnimatedPower(ui.powerW)
    val panels = ui.devices.flatMap { it.live.panels }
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
                Text(
                    text = stringResource(R.string.detail_live_power),
                    style = MaterialTheme.typography.labelMedium,
                    color = onContainer.copy(alpha = 0.8f),
                    modifier = Modifier.weight(1f),
                )
                StatusDot(
                    color = if (producing) onContainer else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(end = 6.dp),
                    pulsing = producing,
                )
                Text(
                    text = when {
                        !ui.real -> stringResource(R.string.status_offline)
                        producing -> stringResource(R.string.status_producing)
                        else -> stringResource(R.string.status_idle)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = onContainer.copy(alpha = 0.8f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = formatPower(animatedPower.toDouble()),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = onContainer,
            )
            AnimatedVisibility(
                visible = panels.isNotEmpty(),
                enter = fadeIn(tween(SolarMotion.Fade, easing = SolarMotion.EasingEmphasized)) + expandVertically(
                    animationSpec = tween(SolarMotion.Medium, easing = SolarMotion.EasingEmphasized),
                ),
                exit = fadeOut(tween(SolarMotion.Fast)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    panels.forEach { panel ->
                        Column {
                            Text(
                                text = stringResource(R.string.panel_number, panel.index),
                                style = MaterialTheme.typography.labelMedium,
                                color = onContainer.copy(alpha = 0.8f),
                            )
                            Text(
                                text = formatPower(panel.powerW),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = onContainer,
                            )
                            Text(
                                text = stringResource(
                                    R.string.panel_dc, formatTemp(panel.temperatureC), formatVoltage(panel.dcVoltage),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = onContainer.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EquipmentRow(
    row: DeviceRowUi,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val animatedPower = rememberAnimatedPower(row.live.powerW)

    Card(
        onClick = onOpen,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusDot(
                    color = if (row.live.producing) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    pulsing = row.live.producing,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = row.equipment.alias.ifBlank { row.equipment.serial },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(
                            row.equipment.serial.takeIf { row.equipment.alias.isNotBlank() },
                            row.equipment.model.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = formatPower(animatedPower.toDouble()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.detail_options))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.cd_edit)) },
                            onClick = {
                                menuOpen = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_remove), color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuOpen = false
                                onRemove()
                            },
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = row.live.panels.isNotEmpty(),
                enter = fadeIn(tween(SolarMotion.Fade)) + expandVertically(
                    animationSpec = tween(SolarMotion.Medium, easing = SolarMotion.EasingEmphasized),
                ),
                exit = fadeOut(tween(SolarMotion.Fast)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.live.panels.forEach { panel ->
                        PanelChip(panel, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelChip(panel: PanelReading, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = stringResource(R.string.panel_power, panel.index, formatPower(panel.powerW)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${formatTemp(panel.temperatureC)} · ${formatVoltage(panel.dcVoltage)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
