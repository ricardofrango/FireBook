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
        // Uploaded photos go to a folder of the project, ignored by git. Stg and prod use an S3-compatible bucket.
        "STORAGE_TYPE" to "local",
        "STORAGE_LOCAL_DIR" to rootProject.layout.projectDirectory.dir("local-storage").asFile.absolutePath,
    )
    localDefaults.forEach { (name, default) ->
        environment(name, providers.environmentVariable(name).getOrElse(default))
    }
}

// A sample maintenance report, to look at the layout: build/reports/sample-report.pdf
tasks.register<JavaExec>("renderSampleReport") {
    description = "Draws a sample maintenance report into build/reports/sample-report.pdf"
    group = "reports"
    classpath = sourceSets["test"].runtimeClasspath
    mainClass = "com.ricardofrango.firebook.reports.pdf.SampleReportKt"
    val output = layout.buildDirectory.file("reports/sample-report.pdf")
    outputs.file(output)
    argumentProviders.add(CommandLineArgumentProvider { listOf(output.get().asFile.absolutePath) })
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
    implementation(libs.awssdk.s3) {
        // The lighter URL connection client below instead of Netty and Apache
        exclude(group = "software.amazon.awssdk", module = "netty-nio-client")
        exclude(group = "software.amazon.awssdk", module = "apache-client")
    }
    implementation(libs.awssdk.urlConnectionClient)
    implementation(libs.pdfbox)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.ktor.clientContentNegotiation)
    testImplementation(libs.kotlin.testJunit)
    testImplementation(libs.testcontainers.postgresql)
}