package com.ricardofrango.firebook

import android.app.Application
import com.ricardofrango.firebook.auth.data.KeystoreTokenStorage
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.di.initKoin

class FireBookApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val config = AppConfig.create(BuildConfig.FIREBOOK_ENVIRONMENT, BuildConfig.API_BASE_URL)
        initKoin(config, KeystoreTokenStorage(this))
    }
}
