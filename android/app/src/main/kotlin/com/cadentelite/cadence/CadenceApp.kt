package com.cadentelite.cadence

import android.app.Application
import com.cadentelite.cadence.di.AppContainer

class CadenceApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
