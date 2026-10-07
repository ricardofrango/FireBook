package com.ricardofrango.firebook

import com.ricardofrango.firebook.config.ServerConfig
import io.ktor.server.application.*
import io.ktor.server.netty.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun main(args: Array<String>) = EngineMain.main(args)

fun Application.module() {
    val serverConfig = ServerConfig.from(environment.config)
    log.info("Starting FireBook server in ${serverConfig.environment.id} environment")

    routing {
        get("/") {
            call.respondText(sayHello("Ktor"))
        }
    }
}
