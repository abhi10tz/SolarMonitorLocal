package com.solarmonitor.local.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.solarmonitor.local.ui.components.SolarMotion
import com.solarmonitor.local.ui.screens.deviceconfig.DeviceConfigScreen
import com.solarmonitor.local.ui.screens.equipmentedit.EquipmentEditScreen
import com.solarmonitor.local.ui.screens.localconnect.LocalConnectScreen
import com.solarmonitor.local.ui.screens.overview.OverviewScreen
import com.solarmonitor.local.ui.screens.plantdetail.PlantDetailScreen
import com.solarmonitor.local.ui.screens.plantedit.PlantEditScreen
import com.solarmonitor.local.ui.screens.settings.SettingsScreen

@Composable
fun SolarMonitorNavHost(
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = Overview,
        // Opaque theme background behind both screens: during slides a sliver
        // at the edge is covered by neither screen — without this the raw
        // window background flashes through (flicker on back-press).
        modifier = Modifier.background(MaterialTheme.colorScheme.background),
        enterTransition = { SolarMotion.ScreenEnter },
        exitTransition = { SolarMotion.ScreenExit },
        popEnterTransition = { SolarMotion.ScreenPopEnter },
        popExitTransition = { SolarMotion.ScreenPopExit },
    ) {
        composable<Overview> {
            OverviewScreen(
                onPlantClick = { navController.navigate(PlantDetail(plantId = it)) },
                onAddPlant = { navController.navigate(PlantEdit(plantId = NEW_ID)) },
                onOpenSettings = { navController.navigate(Settings) },
            )
        }

        composable<Settings> {
            val context = LocalContext.current
            val versionName = remember(context) {
                try {
                    val pm = context.packageManager
                    val info = pm.getPackageInfo(
                        context.packageName,
                        android.content.pm.PackageManager.PackageInfoFlags.of(0),
                    )
                    info.versionName.orEmpty()
                } catch (_: Exception) {
                    ""
                }
            }
            SettingsScreen(
                versionName = versionName,
                onBack = { navController.popBackStack() },
                onOpenLocalView = { navController.navigate(LocalView) },
            )
        }

        composable<LocalView> {
            LocalConnectScreen(onBack = { navController.popBackStack() })
        }

        composable<PlantDetail> { backStackEntry ->
            val args = backStackEntry.toRoute<PlantDetail>()
            PlantDetailScreen(
                plantId = args.plantId,
                onBack = { navController.popBackStack() },
                onEditPlant = { navController.navigate(PlantEdit(plantId = args.plantId)) },
                onAddEquipment = {
                    navController.navigate(
                        EquipmentEdit(equipmentId = NEW_ID, plantId = args.plantId),
                    )
                },
                onOpenEquipment = { navController.navigate(DeviceConfig(equipmentId = it)) },
                onEditEquipment = {
                    navController.navigate(
                        EquipmentEdit(equipmentId = it, plantId = args.plantId),
                    )
                },
            )
        }

        composable<PlantEdit>(
            enterTransition = { SolarMotion.SheetEnter },
            exitTransition = { SolarMotion.SheetExit },
            popEnterTransition = { SolarMotion.SheetUnderEnter },
            popExitTransition = { SolarMotion.SheetExit },
        ) { backStackEntry ->
            val args = backStackEntry.toRoute<PlantEdit>()
            PlantEditScreen(
                plantId = args.plantId,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }

        composable<EquipmentEdit>(
            enterTransition = { SolarMotion.SheetEnter },
            exitTransition = { SolarMotion.SheetExit },
            popEnterTransition = { SolarMotion.SheetUnderEnter },
            popExitTransition = { SolarMotion.SheetExit },
        ) { backStackEntry ->
            val args = backStackEntry.toRoute<EquipmentEdit>()
            EquipmentEditScreen(
                equipmentId = args.equipmentId,
                plantId = args.plantId,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }

        composable<DeviceConfig> { backStackEntry ->
            val args = backStackEntry.toRoute<DeviceConfig>()
            DeviceConfigScreen(
                equipmentId = args.equipmentId,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
