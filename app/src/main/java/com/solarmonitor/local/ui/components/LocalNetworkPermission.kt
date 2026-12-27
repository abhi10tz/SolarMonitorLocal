package com.solarmonitor.local.ui.components

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

private const val AccessLocalNetwork = "android.permission.ACCESS_LOCAL_NETWORK"
private const val Android17Api = 37

/**
 * Runs an action only after Android 17's local-network permission is granted.
 * Android 16 and older retain their existing INTERNET-based behavior.
 */
@Composable
fun rememberLocalNetworkPermissionGate(
    onDenied: () -> Unit = {},
): ((() -> Unit) -> Unit) {
    val context = LocalContext.current
    val latestDenied by rememberUpdatedState(onDenied)
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = pendingAction
        pendingAction = null
        if (granted) action?.invoke() else latestDenied()
    }

    return remember(context, launcher) {
        { action ->
            val granted = Build.VERSION.SDK_INT < Android17Api ||
                ContextCompat.checkSelfPermission(context, AccessLocalNetwork) == PackageManager.PERMISSION_GRANTED
            if (granted) action() else {
                pendingAction = action
                launcher.launch(AccessLocalNetwork)
            }
        }
    }
}
