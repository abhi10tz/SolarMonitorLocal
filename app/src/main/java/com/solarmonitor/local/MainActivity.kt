package com.solarmonitor.local

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.solarmonitor.local.ui.navigation.SolarMonitorNavHost
import com.solarmonitor.local.ui.theme.SolarMonitorTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SolarMonitorTheme {
                SolarMonitorNavHost()
            }
        }
    }
}