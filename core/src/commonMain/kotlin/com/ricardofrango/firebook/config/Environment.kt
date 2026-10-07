package com.ricardofrango.firebook.config

/**
 * Deployment environment shared by the apps and the server.
 *
 * Promotion order is [DEV], then [STG], then [PROD]. Each environment has its own
 * configuration, database, Firebase project, and secrets.
 *
 * @property id Identifier used in configuration (build variants, `FIREBOOK_ENV`).
 */
enum class Environment(val id: String) {
    DEV("dev"),
    STG("stg"),
    PROD("prod");

    companion object {
        /**
         * Returns the environment matching [id], ignoring case and surrounding whitespace.
         *
         * @throws IllegalArgumentException if [id] is not `dev`, `stg`, or `prod`.
         */
        fun fromId(id: String): Environment {
            val normalized = id.trim().lowercase()
            return entries.firstOrNull { it.id == normalized }
                ?: throw IllegalArgumentException(
                    "Unknown environment '$id'. Expected one of: ${entries.joinToString { it.id }}"
                )
        }
    }
}
