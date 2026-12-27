package com.solarmonitor.local

import android.app.Application
import com.solarmonitor.local.di.AppContainer

class SolarMonitorApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}