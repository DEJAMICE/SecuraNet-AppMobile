package com.example.securanet

import android.app.Application
import com.example.securanet.common.AppContainer
import com.example.securanet.common.DefaultAppContainer
import org.osmdroid.config.Configuration
import java.io.File

class SecuraNetApplication : Application() {

    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)

        // osmdroid (OpenStreetMap): identify the app to the tile servers and keep
        // the tile cache in app-private storage (no storage permission needed).
        Configuration.getInstance().apply {
            userAgentValue = "SecuraNet-Android/${BuildConfig.VERSION_NAME}"
            osmdroidBasePath = File(filesDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid/tiles")
        }
    }
}
