package com.ricardofrango.firebook

import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.ricardofrango.firebook.presentation.theme.ThemeChoice
import com.ricardofrango.firebook.presentation.theme.ThemeSettings
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

class MainActivity : ComponentActivity() {

    private val requestLocalNetwork = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The status and navigation bar icons follow the theme chosen in "A minha conta", not only the system's
        val theme = GlobalContext.get().get<ThemeSettings>()
        lifecycleScope.launch { theme.choice.collect(::applySystemBars) }
        requestLocalNetworkIfDeclared()

        setContent {
            App()
        }
    }

    private fun applySystemBars(choice: ThemeChoice) {
        val dark = { resources: Resources ->
            choice.isDark(resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES)
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT, dark),
            // The scrims enableEdgeToEdge uses by default
            navigationBarStyle = SystemBarStyle.auto(Color.argb(0xe6, 0xFF, 0xFF, 0xFF), Color.argb(0x80, 0x1b, 0x1b, 0x1b), dark),
        )
    }

    /**
     * Android 17's local network permission, which only the dev build declares: it talks to the server on the
     * developer's machine over Wi-Fi. Without it every request to that server hangs until it times out.
     * Android remembers the answer, so the dialog shows only until it is granted or denied.
     */
    private fun requestLocalNetworkIfDeclared() {
        if (Build.VERSION.SDK_INT < ANDROID_17 || !declares(LOCAL_NETWORK)) return
        if (checkSelfPermission(LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
            requestLocalNetwork.launch(LOCAL_NETWORK)
        }
    }

    private fun declares(permission: String): Boolean =
        packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions?.contains(permission) == true

    private companion object {
        // By name: the SDK the app compiles against may not have the constant
        const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
        const val ANDROID_17 = 37
    }
}
