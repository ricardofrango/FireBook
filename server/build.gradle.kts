plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktor)
}

group = "com.ricardofrango.firebook"
version = "1.0.0"
application {
    mainClass = "com.ricardofrango.firebook.ApplicationKt"
}

// Local runs use the dev environment and the local dev database (see README);
// deployed servers set these variables themselves.
tasks.named<JavaExec>("run") {
    val localDefaults = mapOf(
        "FIREBOOK_ENV" to "dev",
        "DATABASE_URL" to "jdbc:postgresql://localhost:5432/firebook_dev",
        "DATABASE_USER" to "firebook",
        "DATABASE_PASSWORD" to "firebook",
    )
    localDefaults.forEach { (name, default) ->
        environment(name, providers.environmentVariable(name).getOrElse(default))
    }
}

dependencies {
    api(project(":core"))
    implementation(libs.logback)
    implementation(libs.ktor.serverCore)
    implementation(libs.ktor.serverNetty)
    implementation(libs.postgresql)
    implementation(libs.hikari)
    implementation(libs.flyway.core)
    runtimeOnly(libs.flyway.postgresql)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.kotlin.testJunit)
    testImplementation(libs.testcontainers.postgresql)
}