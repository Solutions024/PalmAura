package com.palm.aura

import android.app.Application
import android.util.Log
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class AuraApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Log.d("AuraApplication", "Application created - Hilt initialized")
    }
}