package com.ricardofrango.firebook.config

import io.ktor.server.config.*
import java.time.Duration
import kotlin.test.*

class ServerConfigTest {

    private val validSettings = mapOf(
        "firebook.environment" to "prod",
        "firebook.database.url" to "jdbc:postgresql://db.example.com:5432/firebook_prod",
        "firebook.database.user" to "firebook",
        "firebook.database.password" to "secret",
        "firebook.auth.jwtSecret" to "jwt-secret-with-at-least-32-characters",
        "firebook.report.series.official" to "true",
        "firebook.storage.type" to "s3",
        "firebook.storage.s3.endpoint" to "https://storage.example.com",
        "firebook.storage.s3.bucket" to "firebook-prod",
        "firebook.storage.s3.accessKeyId" to "key-id",
        "firebook.storage.s3.secretAccessKey" to "bucket-secret",
    )

    private fun configWith(vararg overrides: Pair<String, String>, without: String? = null): MapApplicationConfig {
        val settings = (validSettings + overrides).filterKeys { it != without }
        return MapApplicationConfig(*settings.toList().toTypedArray())
    }

    @Test
    fun from_readsAllSettings() {
        val config = ServerConfig.from(configWith())

        assertEquals(Environment.PROD, config.environment)
        assertEquals("jdbc:postgresql://db.example.com:5432/firebook_prod", config.database.url)
        assertEquals("firebook", config.database.user)
        assertEquals("secret", config.database.password)
        assertEquals(10, config.database.maxPoolSize)
    }

    @Test
    fun from_failsWhenEnvironmentIsMissing() {
        val error = assertFailsWith<IllegalStateException> { ServerConfig.from(configWith(without = "firebook.environment")) }

        assertContains(error.message.orEmpty(), "FIREBOOK_ENV")
    }

    @Test
    fun from_failsWhenEnvironmentIsUnknown() {
        assertFailsWith<IllegalArgumentException> {
            ServerConfig.from(configWith("firebook.environment" to "local"))
        }
    }

    @Test
    fun from_failsWhenDatabaseUrlIsMissing() {
        val error = assertFailsWith<IllegalStateException> { ServerConfig.from(configWith(without = "firebook.database.url")) }

        assertContains(error.message.orEmpty(), "DATABASE_URL")
    }

    @Test
    fun from_rejectsNonPostgresDatabaseUrl() {
        assertFailsWith<IllegalStateException> {
            ServerConfig.from(configWith("firebook.database.url" to "jdbc:h2:mem:firebook"))
        }
    }

    @Test
    fun from_failsWhenDatabaseUserIsMissing() {
        val error = assertFailsWith<IllegalStateException> { ServerConfig.from(configWith(without = "firebook.database.user")) }

        assertContains(error.message.orEmpty(), "DATABASE_USER")
    }

    @Test
    fun from_rejectsInvalidPoolSize() {
        assertFailsWith<IllegalStateException> {
            ServerConfig.from(configWith("firebook.database.maxPoolSize" to "0"))
        }
    }

    @Test
    fun pool_keepsEveryConnectionOpen_byDefault() {
        val database = ServerConfig.from(configWith("firebook.database.maxPoolSize" to "4")).database

        // As before these settings existed: HikariCP's defaults, the pool always full
        assertEquals(4, database.minIdle)
        assertEquals(600_000L, database.idleTimeoutMs)
    }

    @Test
    fun pool_canCloseEveryIdleConnection_soTheServerCanSleep() {
        val database = ServerConfig.from(
            configWith(
                "firebook.database.minIdle" to "0",
                "firebook.database.idleTimeoutMs" to "10000",
            )
        ).database

        assertEquals(0, database.minIdle)
        assertEquals(10_000L, database.idleTimeoutMs)
    }

    @Test
    fun pool_rejectsMinIdleOutsideZeroToThePoolSize() {
        listOf("-1", "11", "none").forEach { value ->
            val error = assertFailsWith<IllegalStateException>(value) {
                ServerConfig.from(configWith("firebook.database.minIdle" to value))
            }
            assertContains(error.message.orEmpty(), "DATABASE_MIN_IDLE")
        }
    }

    @Test
    fun pool_rejectsAnIdleTimeoutBelowHikariCpsMinimum() {
        listOf("9999", "soon").forEach { value ->
            val error = assertFailsWith<IllegalStateException>(value) {
                ServerConfig.from(configWith("firebook.database.idleTimeoutMs" to value))
            }
            assertContains(error.message.orEmpty(), "DATABASE_IDLE_TIMEOUT_MS")
        }
    }

    @Test
    fun toString_hidesSecrets() {
        val config = ServerConfig.from(
            configWith(
                "firebook.auth.bootstrapAdmin.email" to "admin@alarmes24.pt",
                "firebook.auth.bootstrapAdmin.password" to "admin-password-value",
            )
        )

        assertFalse(config.toString().contains("secret"))
        assertFalse(config.toString().contains("admin-password-value"))
    }

    @Test
    fun auth_usesDefaultsAndNoBootstrapAdmin() {
        val auth = ServerConfig.from(configWith()).auth

        assertEquals(Duration.ofMinutes(60), auth.accessTokenTtl)
        assertEquals(Duration.ofHours(24), auth.refreshTokenTtl)
        assertNull(auth.bootstrapAdmin)
    }

    @Test
    fun auth_readsTokenLifetimes() {
        val auth = ServerConfig.from(
            configWith("firebook.auth.accessTokenMinutes" to "15", "firebook.auth.refreshTokenHours" to "8")
        ).auth

        assertEquals(Duration.ofMinutes(15), auth.accessTokenTtl)
        assertEquals(Duration.ofHours(8), auth.refreshTokenTtl)
    }

    @Test
    fun auth_failsWhenJwtSecretIsMissingOrShort() {
        val missing = assertFailsWith<IllegalStateException> { ServerConfig.from(configWith(without = "firebook.auth.jwtSecret")) }
        assertContains(missing.message.orEmpty(), "JWT_SECRET")

        assertFailsWith<IllegalStateException> { ServerConfig.from(configWith("firebook.auth.jwtSecret" to "too-short")) }
    }

    @Test
    fun auth_readsBootstrapAdmin() {
        val admin = ServerConfig.from(
            configWith(
                "firebook.auth.bootstrapAdmin.email" to "admin@alarmes24.pt",
                "firebook.auth.bootstrapAdmin.password" to "admin-password-value",
            )
        ).auth.bootstrapAdmin

        assertEquals(BootstrapAdminConfig("admin@alarmes24.pt", "admin-password-value", "Administrator"), admin)
    }

    @Test
    fun auth_failsWhenOnlyBootstrapEmailIsSet() {
        assertFailsWith<IllegalStateException> {
            ServerConfig.from(configWith("firebook.auth.bootstrapAdmin.email" to "admin@alarmes24.pt"))
        }
    }

    @Test
    fun cors_isEmptyWhenNotSet() {
        assertEquals(emptyList(), ServerConfig.from(configWith()).corsAllowedOrigins)
    }

    @Test
    fun cors_readsCommaSeparatedOrigins() {
        val config = ServerConfig.from(
            configWith("firebook.cors.allowedOrigins" to " https://app.example.com/ , https://admin.example.com:8443"),
        )

        assertEquals(listOf("https://app.example.com", "https://admin.example.com:8443"), config.corsAllowedOrigins)
    }

    @Test
    fun cors_rejectsWildcardsAndPaths() {
        assertFailsWith<IllegalStateException> { ServerConfig.from(configWith("firebook.cors.allowedOrigins" to "*")) }
        assertFailsWith<IllegalStateException> {
            ServerConfig.from(configWith("firebook.cors.allowedOrigins" to "https://app.example.com/login"))
        }
    }

    @Test
    fun cors_requiresHttpsOutsideDev() {
        assertFailsWith<IllegalStateException> {
            ServerConfig.from(configWith("firebook.cors.allowedOrigins" to "http://app.example.com"))
        }
        val dev = ServerConfig.from(
            configWith("firebook.environment" to "dev", "firebook.cors.allowedOrigins" to "http://localhost:8081"),
        )
        assertEquals(listOf("http://localhost:8081"), dev.corsAllowedOrigins)
    }

    @Test
    fun storage_s3_readsTheBucket_andHidesTheKeys() {
        val storage = assertIs<StorageConfig.S3>(ServerConfig.from(configWith()).storage)

        assertEquals("https://storage.example.com", storage.endpoint)
        assertEquals("auto", storage.region)
        assertEquals("firebook-prod", storage.bucket)
        assertEquals(true, storage.pathStyle)
        assertFalse(storage.toString().contains("bucket-secret"))
        assertFalse(storage.toString().contains("key-id"))
    }

    @Test
    fun storage_failsWhenTheBucketIsMissing() {
        val error = assertFailsWith<IllegalStateException> { ServerConfig.from(configWith(without = "firebook.storage.s3.bucket")) }

        assertContains(error.message.orEmpty(), "STORAGE_S3_BUCKET")
    }

    @Test
    fun storage_localOnlyInDev() {
        val local = arrayOf("firebook.storage.type" to "local", "firebook.storage.local.dir" to "/tmp/files")

        assertFailsWith<IllegalStateException> { ServerConfig.from(configWith(*local)) }
        assertEquals(StorageConfig.Local("/tmp/files"), ServerConfig.from(configWith(*local, "firebook.environment" to "dev")).storage)
    }

    @Test
    fun reportSeries_defaultsToProvisional() {
        val config = ServerConfig.from(configWith("firebook.environment" to "stg", without = "firebook.report.series.official"))

        assertEquals(ReportSeriesConfig(code = "PROV", prefix = "PROV", yearly = true, official = false), config.reportSeries)
        assertEquals(TechnicalLeadConfig(name = null, nif = null), config.technicalLead)
    }

    @Test
    fun reportSeries_readsEnvironment() {
        val config = ServerConfig.from(
            configWith(
                "firebook.report.series.code" to "AL24",
                "firebook.report.series.prefix" to "AL",
                "firebook.report.series.yearly" to "false",
                "firebook.report.technicalLead.name" to "Maria Silva",
                "firebook.report.technicalLead.nif" to "123456789",
            ),
        )

        assertEquals(ReportSeriesConfig(code = "AL24", prefix = "AL", yearly = false, official = true), config.reportSeries)
        assertEquals(TechnicalLeadConfig(name = "Maria Silva", nif = "123456789"), config.technicalLead)
    }

    @Test
    fun prod_refusesANonOfficialSeries() {
        val error = assertFailsWith<IllegalStateException> {
            ServerConfig.from(configWith(without = "firebook.report.series.official"))
        }

        assertContains(error.message.orEmpty(), "REPORT_SERIES_OFFICIAL")
    }
}
