plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktor)
    alias(libs.plugins.kotlinSerialization)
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
        // Readable log lines locally; stg and prod keep the default, JSON
        "LOG_FORMAT" to "TEXT",
        // 8082, so it does not clash with other local servers on 8080. Deployed servers set PORT.
        "PORT" to "8082",
        "DATABASE_URL" to "jdbc:postgresql://localhost:5433/firebook_dev",
        "DATABASE_USER" to "firebook",
        "DATABASE_PASSWORD" to "firebook",
        // Local-only values. Stg and prod set their own secret and admin.
        "JWT_SECRET" to "dev-only-jwt-secret-not-for-stg-or-prod",
        "BOOTSTRAP_ADMIN_EMAIL" to "admin@firebook.dev",
        "BOOTSTRAP_ADMIN_PASSWORD" to "firebook-dev-admin",
        // The web app dev server (see app/webApp/build.gradle.kts)
        "CORS_ALLOWED_ORIGINS" to "http://localhost:8081",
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
    implementation(libs.ktor.serverAuth)
    implementation(libs.ktor.serverAuthJwt)
    implementation(libs.ktor.serverContentNegotiation)
    implementation(libs.ktor.serverStatusPages)
    implementation(libs.ktor.serverCors)
    implementation(libs.ktor.serializationKotlinxJson)
    implementation(libs.bcrypt)
    implementation(libs.postgresql)
    implementation(libs.hikari)
    implementation(libs.exposed.core)
    implementation(libs.exposed.jdbc)
    implementation(libs.exposed.javaTime)
    implementation(libs.flyway.core)
    runtimeOnly(libs.flyway.postgresql)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.ktor.clientContentNegotiation)
    testImplementation(libs.kotlin.testJunit)
    testImplementation(libs.testcontainers.postgresql)
}