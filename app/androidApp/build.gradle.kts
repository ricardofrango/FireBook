import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(project(":app:shared"))
    // The Koin module type, for passing the offline module to initKoin (FireBookApplication)
    implementation(libs.koin.core)

    implementation(libs.androidx.activity.compose)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

// The dev app talks to the server on this machine. A phone reaches it through this machine's
// address on the local network, which can change, so it is found at build time:
// `firebook.devHost` in local.properties if set (another interface, or a server on another
// machine); otherwise the first local network IPv4 address of an active interface; otherwise
// 10.0.2.2, the host as seen from the emulator. The emulator can use the network address too.
// Rebuild the dev app after the address changes.
val devHost: String = run {
    val localProperties = Properties().apply {
        rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    }
    localProperties.getProperty("firebook.devHost")?.trim()?.takeIf { it.isNotEmpty() }
        ?: NetworkInterface.getNetworkInterfaces().asSequence()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual }
            .flatMap { it.inetAddresses.asSequence() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress }
            ?.hostAddress
        ?: "10.0.2.2"
}

// Backend address per environment. Override with -Pfirebook.<env>.apiBaseUrl=... or the
// FIREBOOK_<ENV>_API_BASE_URL environment variable. Stg and prod are blank until their
// backends exist.
val defaultApiBaseUrls = mapOf(
    "dev" to "http://$devHost:8082",
    "stg" to "",
    "prod" to "",
)

android {
    namespace = "com.ricardofrango.firebook"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.ricardofrango.firebook"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    flavorDimensions += "environment"
    productFlavors {
        defaultApiBaseUrls.forEach { (environment, defaultUrl) ->
            create(environment) {
                dimension = "environment"
                // Non-prod builds get their own app ID and name so all three install side by side
                if (environment != "prod") {
                    applicationIdSuffix = ".$environment"
                    versionNameSuffix = "-$environment"
                }
                resValue("string", "app_name", if (environment == "prod") "FireBook" else "FireBook ${environment.uppercase()}")
                val apiBaseUrl = providers.gradleProperty("firebook.$environment.apiBaseUrl")
                    .orElse(providers.environmentVariable("FIREBOOK_${environment.uppercase()}_API_BASE_URL"))
                    .getOrElse(defaultUrl)
                buildConfigField("String", "FIREBOOK_ENVIRONMENT", "\"$environment\"")
                buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
            }
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }
}