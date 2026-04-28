package com.forge.bridge.data.remote.api

import com.forge.bridge.data.remote.api.routes.generateRoutes
import com.forge.bridge.data.remote.api.routes.providerRoutes
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.cors.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BridgeServer @Inject constructor(
    private val generateRoutes: generateRoutes,
    private val providerRoutes: providerRoutes
) {
    private var server: NettyApplicationEngine? = null

    fun start() {
        if (server != null) return
        server = embeddedServer(Netty, port = 8745, host = "127.0.0.1") {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            install(CORS) {
                allowHost("localhost:8745")
                allowHost("127.0.0.1:8745")
                allowMethod(HttpMethod.Get)
                allowMethod(HttpMethod.Post)
                allowMethod(HttpMethod.Delete)
                allowHeader(HttpHeaders.ContentType)
                allowHeader(HttpHeaders.Authorization)
            }
            routing {
                route("/api/v1") {
                    generateRoutes.register(this)
                    providerRoutes.register(this)
                }
            }
        }.start(wait = false)
    }

    fun stop() {
        server?.stop(1000, 2000)
        server = null
    }

    fun isRunning(): Boolean = server != null
}
