package com.ricardofrango.firebook

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.ricardofrango.firebook.auth.data.BrowserTokenStorage
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.di.initKoin
import com.ricardofrango.firebook.settings.BrowserDeviceSettings

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    initKoin(AppConfig.create(WebBuildConfig.FIREBOOK_ENVIRONMENT, WebBuildConfig.API_BASE_URL, WebBuildConfig.APP_VERSION), BrowserTokenStorage(), BrowserDeviceSettings())
    ComposeViewport {
        App()
    }
}
