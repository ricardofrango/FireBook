plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktor)
}

group = "com.ricardofrango.firebook"
version = "1.0.0"
application {
    mainClass = "com.ricardofrango.firebook.ApplicationKt"
}

// Local runs use the dev environment; deployed servers set FIREBOOK_ENV themselves.
tasks.named<JavaExec>("run") {
    environment("FIREBOOK_ENV", providers.environmentVariable("FIREBOOK_ENV").getOrElse("dev"))
}

dependencies {
    api(project(":core"))
    implementation(libs.logback)
    implementation(libs.ktor.serverCore)
    implementation(libs.ktor.serverNetty)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.kotlin.testJunit)
}