package com.example.perran

import android.app.Application
import com.example.perran.di.DefaultPerranContainer
import com.example.perran.di.PerranContainer

/**
 * Custom [Application] class initializing the dependency container for Perran.
 */
class PerranApplication : Application() {

    lateinit var container: PerranContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultPerranContainer(this)
    }
}
