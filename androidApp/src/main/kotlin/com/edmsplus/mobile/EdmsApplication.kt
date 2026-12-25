package com.edmsplus.mobile

import android.app.Application
import com.edmsplus.mobile.shared.initKoin
import org.koin.android.ext.koin.androidContext

class EdmsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin(extraModules = flavorModules()) {
            androidContext(this@EdmsApplication)
        }
    }
}
