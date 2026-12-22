package com.ricardofrango.firebook.config

/**
 * Configuration of the client apps for the [environment] they were built for.
 *
 * Platform entry points create it from build settings (Android build variants,
 * iOS xcconfig) and pass it to the shared code; it is never hardcoded in shared code.
 *
 * @property apiBaseUrl Backend base URL without a trailing slash. Empty while the
 * backend address for the environment is not yet configured.
 * @property appVersion The app's version as "Sobre" shows it, for example "1.0 (42)". Empty when the platform does
 * not tell it (the web).
 */
data class AppConfig(
    val environment: Environment,
    val apiBaseUrl: String,
    val appVersion: String = "",
) {
    /** True when a backend address is configured for this build. */
    val isApiConfigured: Boolean get() = apiBaseUrl.isNotEmpty()

    companion object {
        /**
         * Builds the configuration from raw build values.
         *
         * @throws IllegalArgumentException if [environmentId] is unknown, or if a
         * non-dev environment is configured with a URL that is not HTTPS.
         */
        fun create(environmentId: String, apiBaseUrl: String, appVersion: String = ""): AppConfig {
            val environment = Environment.fromId(environmentId)
            val url = apiBaseUrl.trim().trimEnd('/')
            require(url.isEmpty() || environment == Environment.DEV || url.startsWith("https://")) {
                "API base URL for ${environment.id} must use HTTPS: $url"
            }
            return AppConfig(environment, url, appVersion.trim())
        }
    }
}
