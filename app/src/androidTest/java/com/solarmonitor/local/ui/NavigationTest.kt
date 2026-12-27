package com.solarmonitor.local.ui

import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.solarmonitor.local.R
import com.solarmonitor.local.SolarMonitorApp
import com.solarmonitor.local.ui.components.rememberLocalNetworkPermissionGate
import com.solarmonitor.local.ui.navigation.SolarMonitorNavHost
import com.solarmonitor.local.ui.theme.SolarMonitorTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun overviewOpensSettingsThenDiagnosticsAndReturns() {
        // Keep this navigation test independent of the device's network and saved plants.
        (compose.activity.application as SolarMonitorApp).container.coordinator.stop()
        setContent { SolarMonitorNavHost() }
        val back = compose.activity.getString(R.string.cd_back)
        val settings = compose.activity.getString(R.string.overview_settings)
        compose.onNodeWithContentDescription(settings).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.settings_local_view)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.lc_scan)).assertIsDisplayed()
        compose.onNodeWithContentDescription(back).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.settings_about)).assertIsDisplayed()
        compose.onNodeWithContentDescription(back).performClick()
        compose.onNodeWithContentDescription(settings).assertIsDisplayed()
    }

    @Test
    fun networkGateOnlyRunsApprovedActions() {
        var accepted = 0
        var denied = 0
        val permissions = PermissionResults()
        setContent(permissions) {
            val request = rememberLocalNetworkPermissionGate { denied++ }
            Button(onClick = { request { accepted++ } }) { Text("Connect") }
        }
        compose.onNodeWithText("Connect").performClick()
        compose.runOnIdle {
            val needsPermission = Build.VERSION.SDK_INT >= 37
            assertEquals(if (needsPermission) 1 else 0, denied)
            assertEquals(if (needsPermission) 0 else 1, accepted)
            permissions.grant = true
        }
        compose.onNodeWithText("Connect").performClick()
        compose.runOnIdle {
            assertEquals(2, accepted + denied)
            assertEquals(if (Build.VERSION.SDK_INT >= 37) 1 else 2, accepted)
        }
    }

    private fun setContent(permissions: PermissionResults = PermissionResults(), content: @Composable () -> Unit) {
        val context = object : ContextWrapper(compose.activity) {
            override fun checkPermission(permission: String, pid: Int, uid: Int): Int =
                if (permission == LOCAL_NETWORK) PackageManager.PERMISSION_DENIED
                else super.checkPermission(permission, pid, uid)
        }
        compose.setContent {
            CompositionLocalProvider(
                LocalContext provides context,
                LocalActivityResultRegistryOwner provides permissions,
            ) {
                SolarMonitorTheme(content = content)
            }
        }
    }

    // Supply deterministic permission results without changing any real device permissions.
    private class PermissionResults : ActivityResultRegistryOwner {
        var grant = false
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                assertEquals(LOCAL_NETWORK, input)
                dispatchResult(requestCode, grant)
            }
        }
    }

    private companion object {
        const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
    }
}
