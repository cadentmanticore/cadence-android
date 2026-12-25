package com.cadentelite.cadence

import android.app.Application
import com.cadentelite.cadence.di.AppContainer

class CadenceApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        com.cadentelite.cadence.cloud.CrashLog.install(this)
        container = AppContainer(this)
    }
}
