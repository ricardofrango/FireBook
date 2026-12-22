package com.ricardofrango.firebook

import androidx.compose.ui.window.ComposeUIViewController
import com.ricardofrango.firebook.auth.data.KeychainTokenStorage
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.di.initKoin
import com.ricardofrango.firebook.presentation.theme.InterfaceStyleFollowsTheme
import com.ricardofrango.firebook.settings.UserDefaultsDeviceSettings
import platform.Foundation.NSBundle
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController {
    initKoin(appConfigFromInfoPlist(), KeychainTokenStorage(), UserDefaultsDeviceSettings())
    return ComposeUIViewController {
        InterfaceStyleFollowsTheme()
        App()
    }
}

/** Reads the environment values that Config.xcconfig writes into Info.plist, and the app's version and build. */
private fun appConfigFromInfoPlist(): AppConfig {
    val bundle = NSBundle.mainBundle
    val environment = bundle.objectForInfoDictionaryKey("FirebookEnvironment") as? String
        ?: error("FirebookEnvironment is missing from Info.plist")
    val apiBaseUrl = bundle.objectForInfoDictionaryKey("FirebookApiBaseUrl") as? String ?: ""
    val version = bundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String
    val build = bundle.objectForInfoDictionaryKey("CFBundleVersion") as? String
    val appVersion = listOfNotNull(version, build?.let { "($it)" }).joinToString(" ")
    return AppConfig.create(environment, apiBaseUrl, appVersion)
}
