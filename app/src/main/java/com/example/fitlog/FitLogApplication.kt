package com.example.fitlog

import android.app.Application
import com.example.fitlog.di.AppContainer

class FitLogApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
