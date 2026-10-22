package com.ricardofrango.firebook

import androidx.compose.ui.window.ComposeUIViewController
import com.ricardofrango.firebook.auth.data.KeychainTokenStorage
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.di.initKoin
import platform.Foundation.NSBundle
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController {
    initKoin(appConfigFromInfoPlist(), KeychainTokenStorage())
    return ComposeUIViewController { App() }
}

/** Reads the environment values that Config.xcconfig writes into Info.plist. */
private fun appConfigFromInfoPlist(): AppConfig {
    val bundle = NSBundle.mainBundle
    val environment = bundle.objectForInfoDictionaryKey("FirebookEnvironment") as? String
        ?: error("FirebookEnvironment is missing from Info.plist")
    val apiBaseUrl = bundle.objectForInfoDictionaryKey("FirebookApiBaseUrl") as? String ?: ""
    return AppConfig.create(environment, apiBaseUrl)
}
