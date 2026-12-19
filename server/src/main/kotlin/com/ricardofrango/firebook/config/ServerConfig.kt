package com.ricardofrango.firebook.config

import io.ktor.server.config.ApplicationConfig
import java.time.Duration

/**
 * Server settings for the [environment] it runs in, read from `application.conf`
 * and its environment variable overrides.
 */
data class ServerConfig(
    val environment: Environment,
    val database: DatabaseConfig,
    val auth: AuthConfig,
    val corsAllowedOrigins: List<String> = emptyList(),
    val maintenanceIntervals: MaintenanceIntervals = MaintenanceIntervals(),
    val planning: PlanningConfig = PlanningConfig(),
    val storage: StorageConfig,
    val reportSeries: ReportSeriesConfig = ReportSeriesConfig(),
    val technicalLead: TechnicalLeadConfig = TechnicalLeadConfig(),
) {
    companion object {
        /**
         * Reads the settings from [config].
         *
         * @throws IllegalStateException if a required setting is missing or invalid.
         * @throws IllegalArgumentException if the environment is not `dev`, `stg`, or `prod`.
         */
        fun from(config: ApplicationConfig): ServerConfig {
            val environmentId = config.propertyOrNull("firebook.environment")?.getString()
                ?: error("FIREBOOK_ENV is not set. Expected one of: ${Environment.entries.joinToString { it.id }}")
            val environment = Environment.fromId(environmentId)
            return ServerConfig(
                environment = environment,
                database = DatabaseConfig.from(config),
                auth = AuthConfig.from(config),
                corsAllowedOrigins = corsOrigins(config, environment),
                maintenanceIntervals = MaintenanceIntervals.from(config),
                planning = PlanningConfig.from(config),
                storage = StorageConfig.from(config, environment),
                reportSeries = ReportSeriesConfig.from(config, environment),
                technicalLead = TechnicalLeadConfig.from(config),
            )
        }

        /**
         * Reads `CORS_ALLOWED_ORIGINS`, a comma-separated list such as `http://localhost:8081`.
         * Each entry is a full origin (scheme, host, optional port). Wildcards are not allowed,
         * and outside dev every origin must use HTTPS.
         */
        private fun corsOrigins(config: ApplicationConfig, environment: Environment): List<String> {
            val value = config.propertyOrNull("firebook.cors.allowedOrigins")?.getString().orEmpty()
            return value.split(',').map { it.trim().trimEnd('/') }.filter { it.isNotEmpty() }.onEach { origin ->
                check(ORIGIN.matches(origin)) {
                    "CORS_ALLOWED_ORIGINS entry '$origin' must be an origin like https://app.example.com"
                }
                check(environment == Environment.DEV || origin.startsWith("https://")) {
                    "CORS_ALLOWED_ORIGINS entry '$origin' must use HTTPS in ${environment.id}"
                }
            }
        }

        private val ORIGIN = Regex("^https?://[A-Za-z0-9.-]+(:[0-9]{1,5})?$")
    }
}

/**
 * How often extinguishers need a hydraulic test and a charge, and how early to warn. Defaults until the configurable
 * rule sets of REQUIREMENTS section 6.2 exist (decision 13 in section 21); kept out of the code so they can change
 * without a release.
 */
data class MaintenanceIntervals(
    val hydraulicTestYears: Int = 10,
    val chargeYears: Int = 5,
    val dueWarningDays: Int = 90,
) {
    companion object {
        fun from(config: ApplicationConfig): MaintenanceIntervals {
            fun int(path: String, default: Int): Int {
                val value = config.propertyOrNull(path)?.getString() ?: return default
                return value.toIntOrNull()?.takeIf { it > 0 } ?: error("$path must be a positive whole number, was '$value'")
            }
            return MaintenanceIntervals(
                hydraulicTestYears = int("firebook.extinguishers.hydraulicTestYears", 10),
                chargeYears = int("firebook.extinguishers.chargeYears", 5),
                dueWarningDays = int("firebook.extinguishers.dueWarningDays", 90),
            )
        }
    }
}

/**
 * Maintenance alerts (REQUIREMENTS section 5.2): how many days before the first day of the due month to warn, besides
 * the warnings on that day, on the last day of the month, and after it. Configurable, as section 5.2 asks.
 */
data class PlanningConfig(val alertDaysBefore: List<Int> = listOf(60, 30)) {
    companion object {
        fun from(config: ApplicationConfig): PlanningConfig {
            val value = config.propertyOrNull("firebook.planning.alertDaysBefore")?.getString() ?: return PlanningConfig()
            val days = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { day ->
                day.toIntOrNull()?.takeIf { it > 0 } ?: error("firebook.planning.alertDaysBefore must be positive whole numbers, was '$value'")
            }
            return PlanningConfig(days.distinct().sortedDescending())
        }
    }
}

/**
 * The numbering series of the maintenance reports (MVP-012). Until the client decides how reports are numbered
 * (decision 5) the series is provisional: its reports say so and carry no legal value.
 *
 * @property code Identifies the series in the database (`REPORT_SERIES`).
 * @property prefix Starts the number as printed, for example `PROV` in `PROV 2026/0001` (`REPORT_SERIES_PREFIX`).
 * @property yearly Whether the count restarts each year (`REPORT_SERIES_YEARLY`).
 * @property official Whether the series is the company's official one (`REPORT_SERIES_OFFICIAL`).
 */
data class ReportSeriesConfig(
    val code: String = "PROV",
    val prefix: String = "PROV",
    val yearly: Boolean = true,
    val official: Boolean = false,
) {
    companion object {
        /**
         * @throws IllegalStateException if a setting is invalid, or [environment] is prod and the series is not official
         * (prod never issues provisional reports).
         */
        fun from(config: ApplicationConfig, environment: Environment): ReportSeriesConfig {
            fun text(path: String, variable: String, default: String): String {
                val value = config.propertyOrNull(path)?.getString() ?: return default
                return value.trim().takeIf { it.isNotEmpty() } ?: error("$variable must not be blank")
            }
            fun flag(path: String, variable: String, default: Boolean): Boolean {
                val value = config.propertyOrNull(path)?.getString() ?: return default
                return value.trim().toBooleanStrictOrNull() ?: error("$variable must be true or false, was '$value'")
            }
            val series = ReportSeriesConfig(
                code = text("firebook.report.series.code", "REPORT_SERIES", "PROV"),
                prefix = text("firebook.report.series.prefix", "REPORT_SERIES_PREFIX", "PROV"),
                yearly = flag("firebook.report.series.yearly", "REPORT_SERIES_YEARLY", true),
                official = flag("firebook.report.series.official", "REPORT_SERIES_OFFICIAL", false),
            )
            check(environment != Environment.PROD || series.official) {
                "REPORT_SERIES_OFFICIAL must be true in prod: prod never issues provisional reports"
            }
            return series
        }
    }
}

/** The technical lead whose name and NIF are printed on the report (`REPORT_TECHNICAL_LEAD_NAME`, `REPORT_TECHNICAL_LEAD_NIF`). */
data class TechnicalLeadConfig(val name: String? = null, val nif: String? = null) {
    companion object {
        fun from(config: ApplicationConfig): TechnicalLeadConfig {
            fun optional(path: String) = config.propertyOrNull(path)?.getString()?.trim()?.takeIf { it.isNotEmpty() }
            return TechnicalLeadConfig(
                name = optional("firebook.report.technicalLead.name"),
                nif = optional("firebook.report.technicalLead.nif"),
            )
        }
    }
}

/** Where uploaded photos and files are stored. */
sealed interface StorageConfig {
    /** A folder; for local runs only. */
    data class Local(val dir: String) : StorageConfig

    /** An S3-compatible bucket, such as a Railway bucket. */
    data class S3(
        val endpoint: String,
        val region: String,
        val bucket: String,
        val accessKeyId: String,
        val secretAccessKey: String,
        val pathStyle: Boolean,
    ) : StorageConfig {
        override fun toString() = "S3(endpoint=$endpoint, region=$region, bucket=$bucket, pathStyle=$pathStyle)"
    }

    companion object {
        /**
         * @throws IllegalStateException if a setting is missing, or [environment] is not dev and the storage is local
         * (files would be lost when the server is redeployed).
         */
        fun from(config: ApplicationConfig, environment: Environment): StorageConfig {
            fun value(path: String, variable: String): String =
                config.propertyOrNull(path)?.getString()?.takeIf { it.isNotBlank() } ?: error("$variable is not set")
            return when (val type = config.propertyOrNull("firebook.storage.type")?.getString() ?: "s3") {
                "local" -> {
                    check(environment == Environment.DEV) { "STORAGE_TYPE local is only for dev; ${environment.id} needs an S3-compatible bucket" }
                    Local(value("firebook.storage.local.dir", "STORAGE_LOCAL_DIR"))
                }
                "s3" -> S3(
                    endpoint = value("firebook.storage.s3.endpoint", "STORAGE_S3_ENDPOINT"),
                    region = config.propertyOrNull("firebook.storage.s3.region")?.getString() ?: "auto",
                    bucket = value("firebook.storage.s3.bucket", "STORAGE_S3_BUCKET"),
                    accessKeyId = value("firebook.storage.s3.accessKeyId", "STORAGE_S3_ACCESS_KEY_ID"),
                    secretAccessKey = value("firebook.storage.s3.secretAccessKey", "STORAGE_S3_SECRET_ACCESS_KEY"),
                    pathStyle = config.propertyOrNull("firebook.storage.s3.pathStyle")?.getString()?.toBooleanStrictOrNull() ?: true,
                )
                else -> error("STORAGE_TYPE must be local or s3, was '$type'")
            }
        }
    }
}

/**
 * Connection settings for the environment's PostgreSQL database.
 *
 * @property url JDBC URL, for example `jdbc:postgresql://localhost:5432/firebook_dev`.
 * @property minIdle Connections the pool keeps open while idle (`DATABASE_MIN_IDLE`), 0 to [maxPoolSize]. By default
 *   [maxPoolSize]: the pool stays full. 0 lets every idle connection close, so an unused server sends nothing to the
 *   database and can sleep (Railway serverless on stg).
 * @property idleTimeoutMs How long a connection above [minIdle] stays idle before it is closed
 *   (`DATABASE_IDLE_TIMEOUT_MS`), at least HikariCP's minimum of 10000 ms. Default 600000.
 */
data class DatabaseConfig(
    val url: String,
    val user: String,
    val password: String,
    val maxPoolSize: Int,
    val minIdle: Int = maxPoolSize,
    val idleTimeoutMs: Long = DEFAULT_IDLE_TIMEOUT_MS,
) {
    // Keeps the password out of logs and error messages
    override fun toString(): String =
        "DatabaseConfig(url=$url, user=$user, maxPoolSize=$maxPoolSize, minIdle=$minIdle, idleTimeoutMs=$idleTimeoutMs)"

    companion object {
        const val DEFAULT_IDLE_TIMEOUT_MS = 600_000L

        /** HikariCP's smallest idle timeout; a lower one is raised to it with only a warning. */
        const val MIN_IDLE_TIMEOUT_MS = 10_000L

        fun from(config: ApplicationConfig): DatabaseConfig {
            val url = config.propertyOrNull("firebook.database.url")?.getString()
                ?: error("DATABASE_URL is not set")
            check(url.startsWith("jdbc:postgresql://")) {
                "DATABASE_URL must be a PostgreSQL JDBC URL (jdbc:postgresql://...)"
            }
            val user = config.propertyOrNull("firebook.database.user")?.getString()
                ?: error("DATABASE_USER is not set")
            val password = config.propertyOrNull("firebook.database.password")?.getString().orEmpty()
            val maxPoolSize = config.propertyOrNull("firebook.database.maxPoolSize")?.getString() ?: "10"
            val poolSize = maxPoolSize.toIntOrNull()?.takeIf { it > 0 }
                ?: error("DATABASE_MAX_POOL_SIZE must be a positive number")
            val minIdle = config.propertyOrNull("firebook.database.minIdle")?.getString()?.let { value ->
                value.toIntOrNull()?.takeIf { it in 0..poolSize }
                    ?: error("DATABASE_MIN_IDLE must be a number from 0 to DATABASE_MAX_POOL_SIZE ($poolSize)")
            } ?: poolSize
            val idleTimeoutMs = config.propertyOrNull("firebook.database.idleTimeoutMs")?.getString()?.let { value ->
                value.toLongOrNull()?.takeIf { it >= MIN_IDLE_TIMEOUT_MS }
                    ?: error("DATABASE_IDLE_TIMEOUT_MS must be a number of ms, at least $MIN_IDLE_TIMEOUT_MS")
            } ?: DEFAULT_IDLE_TIMEOUT_MS
            return DatabaseConfig(
                url = url,
                user = user,
                password = password,
                maxPoolSize = poolSize,
                minIdle = minIdle,
                idleTimeoutMs = idleTimeoutMs,
            )
        }
    }
}

/**
 * Login and token settings.
 *
 * @property jwtSecret Secret that signs access tokens (`JWT_SECRET`).
 * @property bootstrapAdmin First administrator to create in an empty database, if set.
 */
data class AuthConfig(
    val jwtSecret: String,
    val jwtIssuer: String,
    val jwtAudience: String,
    val accessTokenTtl: Duration,
    val refreshTokenTtl: Duration,
    val bootstrapAdmin: BootstrapAdminConfig?,
) {
    // Keeps secrets out of logs and error messages
    override fun toString(): String =
        "AuthConfig(jwtIssuer=$jwtIssuer, jwtAudience=$jwtAudience, accessTokenTtl=$accessTokenTtl, " +
            "refreshTokenTtl=$refreshTokenTtl, bootstrapAdmin=${bootstrapAdmin?.email})"

    companion object {
        const val MIN_JWT_SECRET_LENGTH = 32

        fun from(config: ApplicationConfig): AuthConfig {
            val jwtSecret = config.propertyOrNull("firebook.auth.jwtSecret")?.getString()
                ?: error("JWT_SECRET is not set")
            check(jwtSecret.length >= MIN_JWT_SECRET_LENGTH) {
                "JWT_SECRET must have at least $MIN_JWT_SECRET_LENGTH characters"
            }
            return AuthConfig(
                jwtSecret = jwtSecret,
                jwtIssuer = config.propertyOrNull("firebook.auth.jwtIssuer")?.getString() ?: "firebook",
                jwtAudience = config.propertyOrNull("firebook.auth.jwtAudience")?.getString() ?: "firebook-app",
                accessTokenTtl = Duration.ofMinutes(config.positiveLong("firebook.auth.accessTokenMinutes", 60, "ACCESS_TOKEN_MINUTES")),
                refreshTokenTtl = Duration.ofHours(config.positiveLong("firebook.auth.refreshTokenHours", 24, "REFRESH_TOKEN_HOURS")),
                bootstrapAdmin = BootstrapAdminConfig.from(config),
            )
        }

        private fun ApplicationConfig.positiveLong(path: String, default: Long, variable: String): Long {
            val value = propertyOrNull(path)?.getString() ?: return default
            return value.toLongOrNull()?.takeIf { it > 0 } ?: error("$variable must be a positive number")
        }
    }
}

/** First administrator, set with `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD`. */
data class BootstrapAdminConfig(
    val email: String,
    val password: String,
    val name: String,
) {
    override fun toString(): String = "BootstrapAdminConfig(email=$email, name=$name)"

    companion object {
        /** Returns null when no bootstrap admin is configured. */
        fun from(config: ApplicationConfig): BootstrapAdminConfig? {
            val email = config.propertyOrNull("firebook.auth.bootstrapAdmin.email")?.getString()
            val password = config.propertyOrNull("firebook.auth.bootstrapAdmin.password")?.getString()
            if (email == null && password == null) return null
            check(email != null && password != null) {
                "BOOTSTRAP_ADMIN_EMAIL and BOOTSTRAP_ADMIN_PASSWORD must be set together"
            }
            val name = config.propertyOrNull("firebook.auth.bootstrapAdmin.name")?.getString() ?: "Administrator"
            return BootstrapAdminConfig(email, password, name)
        }
    }
}
