package com.ricardofrango.firebook

import com.ricardofrango.firebook.config.ServerConfig
import com.ricardofrango.firebook.database.createDataSource
import com.ricardofrango.firebook.database.isReachable
import com.ricardofrango.firebook.database.migrate
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.netty.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun main(args: Array<String>) = EngineMain.main(args)

fun Application.module() {
    val serverConfig = ServerConfig.from(environment.config)
    log.info("Starting FireBook server in ${serverConfig.environment.id} environment")

    val dataSource = createDataSource(serverConfig.database)
    monitor.subscribe(ApplicationStopped) { dataSource.close() }
    val migrationsApplied = migrate(dataSource)
    log.info("Database ready, $migrationsApplied migration(s) applied")

    routing {
        get("/") {
            call.respondText(sayHello("Ktor"))
        }
        get("/health") {
            if (dataSource.isReachable()) {
                call.respondText("OK")
            } else {
                call.respondText("Database unavailable", status = HttpStatusCode.ServiceUnavailable)
            }
        }
    }
}
