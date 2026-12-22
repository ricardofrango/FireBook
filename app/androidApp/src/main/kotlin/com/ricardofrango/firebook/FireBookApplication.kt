package com.ricardofrango.firebook

import android.app.Application
import com.ricardofrango.firebook.auth.data.KeystoreTokenStorage
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.di.initKoin
import com.ricardofrango.firebook.offline.offlineModule
import com.ricardofrango.firebook.offline.startOfflineSync
import com.ricardofrango.firebook.settings.SharedPreferencesDeviceSettings

class FireBookApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val config = AppConfig.create(
            BuildConfig.FIREBOOK_ENVIRONMENT,
            BuildConfig.API_BASE_URL,
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        )
        initKoin(config, KeystoreTokenStorage(this), SharedPreferencesDeviceSettings(this), extraModules = listOf(offlineModule(this)))
        startOfflineSync()
    }
}
