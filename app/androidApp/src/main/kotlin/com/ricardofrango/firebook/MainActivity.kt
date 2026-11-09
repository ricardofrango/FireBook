package com.ricardofrango.firebook

import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts

class MainActivity : ComponentActivity() {

    private val requestLocalNetwork = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        requestLocalNetworkIfDeclared()

        setContent {
            App()
        }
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
