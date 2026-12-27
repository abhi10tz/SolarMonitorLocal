package com.solarmonitor.local.ui.screens.overview

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.solarmonitor.local.R
import com.solarmonitor.local.ui.components.EmptyState
import com.solarmonitor.local.ui.components.SolarMotion
import com.solarmonitor.local.ui.components.StatusDot
import com.solarmonitor.local.ui.components.listEntrance
import com.solarmonitor.local.ui.components.rememberAnimatedPower
import com.solarmonitor.local.ui.components.rememberLocalNetworkPermissionGate
import com.solarmonitor.local.ui.format.message
import com.solarmonitor.local.ui.format.formatPower
import com.solarmonitor.local.ui.format.formatRatedKw

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    onPlantClick: (Long) -> Unit,
    onAddPlant: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: OverviewViewModel = viewModel(factory = OverviewViewModel.factory()),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val moduleStatus = viewModel.moduleStatus.collectAsStateWithLifecycle().value.message()
    val connected by viewModel.connected.collectAsStateWithLifecycle()
    val withLocalNetworkPermission = rememberLocalNetworkPermissionGate(
        onDenied = viewModel::localNetworkPermissionDenied,
    )

    // Auto-connect on app startup so the user doesn't have to tap refresh.
    // autoConnect() is idempotent (no-op while scanning or already connected).
    LaunchedEffect(Unit) {
        withLocalNetworkPermission { viewModel.autoConnect() }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.overview_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                },
                actions = {
                    IconButton(
                        onClick = { withLocalNetworkPermission(viewModel::refresh) },
                        enabled = !refreshing,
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
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.overview_settings))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddPlant,
                icon = {
                    Icon(Icons.Default.Add, contentDescription = null)
                },
                text = { Text(stringResource(R.string.overview_add_plant)) },
                shape = MaterialTheme.shapes.extraLarge,
            )
        },
    ) { padding ->
        val plants = uiState
        if (plants == null) {
            // Room hasn't emitted yet — show nothing rather than
            // flashing the "no plants" empty state on cold start.
            Column(Modifier.fillMaxSize().padding(padding)) { }
        } else if (plants.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(padding)) {
                if (!connected) {
                    ConnectBanner(
                        refreshing = refreshing,
                        moduleStatus = moduleStatus,
                        onConnect = { withLocalNetworkPermission(viewModel::refresh) },
                    )
                }
                EmptyState(
                    title = stringResource(R.string.overview_no_plants),
                    message = stringResource(R.string.overview_no_plants_hint),
                    buttonLabel = stringResource(R.string.overview_add_plant),
                    onAction = onAddPlant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!connected) {
                    item {
                        ConnectBanner(
                            refreshing = refreshing,
                            moduleStatus = moduleStatus,
                            onConnect = { withLocalNetworkPermission(viewModel::refresh) },
                        )
                    }
                }
                item {
                    Column(Modifier.padding(horizontal = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = pluralStringResource(
                                    R.plurals.overview_plant_count,
                                    plants.size,
                                    plants.size,
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            StatusDot(
                                color = if (plants.any { it.real }) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            )
                        }
                        if (moduleStatus.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = moduleStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                itemsIndexed(plants, key = { _, it -> it.id }) { index, plant ->
                    PlantCard(
                        plant = plant,
                        onClick = { onPlantClick(plant.id) },
                        modifier = Modifier
                            .animateItem()
                            .listEntrance(index),
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectBanner(
    refreshing: Boolean,
    moduleStatus: String,
    onConnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.overview_not_connected),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusDot(color = MaterialTheme.colorScheme.outlineVariant)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = moduleStatus.ifBlank { stringResource(R.string.overview_connect_hint) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = onConnect,
                enabled = !refreshing,
            ) {
                if (refreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.overview_connecting))
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.overview_connect))
                }
            }
        }
    }
}

@Composable
private fun PlantCard(
    plant: PlantCardUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animatedPower = rememberAnimatedPower(plant.powerW)
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = SolarMotion.springy()),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = plant.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusDot(
                        color = if (plant.producing) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        pulsing = plant.producing,
                    )
                }
                if (plant.ratedPowerKw > 0) {
                    Text(
                        text = stringResource(
                            R.string.overview_rated_kw,
                            formatRatedKw(plant.ratedPowerKw),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatPower(animatedPower.toDouble()),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (plant.producing) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }
}
