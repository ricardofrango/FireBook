package com.ricardofrango.firebook

import androidx.compose.ui.window.ComposeUIViewController
import com.ricardofrango.firebook.config.AppConfig
import platform.Foundation.NSBundle

fun MainViewController() = ComposeUIViewController { App(appConfigFromInfoPlist()) }

/** Reads the environment values that Config.xcconfig writes into Info.plist. */
private fun appConfigFromInfoPlist(): AppConfig {
    val bundle = NSBundle.mainBundle
    val environment = bundle.objectForInfoDictionaryKey("FirebookEnvironment") as? String
        ?: error("FirebookEnvironment is missing from Info.plist")
    val apiBaseUrl = bundle.objectForInfoDictionaryKey("FirebookApiBaseUrl") as? String ?: ""
    return AppConfig.create(environment, apiBaseUrl)
}
