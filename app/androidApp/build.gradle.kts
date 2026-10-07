import org.jetbrains.kotlin.gradle.dsl.JvmTarget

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

    implementation(libs.androidx.activity.compose)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

// Backend address per environment. Override with -Pfirebook.<env>.apiBaseUrl=... or the
// FIREBOOK_<ENV>_API_BASE_URL environment variable. Stg and prod are blank until their
// backends exist.
val defaultApiBaseUrls = mapOf(
    "dev" to "http://10.0.2.2:8080", // Host machine as seen from the Android emulator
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