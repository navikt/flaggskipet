package no.nav.flaggskipet.infrastructure.clients.aareg

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.config.ApplicationConfig
import io.ktor.server.plugins.di.DependencyRegistry
import io.ktor.server.plugins.di.resolve
import kotlinx.serialization.json.Json
import no.nav.flaggskipet.application.port.AaregClient
import no.nav.flaggskipet.infrastructure.config.stringOrEmpty
import java.net.URI

private const val AAREG_HTTP_CLIENT = "aaregHttpClient"
private const val AAREG_REQUEST_TIMEOUT_MILLIS = 15_000L
private const val AAREG_CONNECT_TIMEOUT_MILLIS = 5_000L
private const val AAREG_SOCKET_TIMEOUT_MILLIS = 10_000L

fun DependencyRegistry.aaregModule() {
    provide<HttpClient>(AAREG_HTTP_CLIENT) { createAaregHttpClient(resolve()) }
        .cleanup(HttpClient::close)
    provide<AaregClient> {
        AaregHttpClient(
            httpClient = resolve(AAREG_HTTP_CLIENT),
            texasClient = resolve(),
            target = resolve<AaregConfig>().target,
        )
    }
}

data class AaregConfig(
    val baseUrl: URI,
    val target: String,
)

fun ApplicationConfig.toAaregConfig(): AaregConfig {
    val baseUrl = stringOrEmpty("aareg.baseUrl").trim()
    val target = stringOrEmpty("aareg.target").trim()

    check(baseUrl.isNotBlank()) {
        "Invalid aareg configuration: aareg.baseUrl must be set"
    }
    check(target.isNotBlank()) {
        "Invalid aareg configuration: aareg.target must be set"
    }

    return AaregConfig(URI(baseUrl), target)
}

internal fun createAaregHttpClient(aaregConfig: AaregConfig): HttpClient = HttpClient(CIO) {
    expectSuccess = false
    defaultRequest {
        url(aaregConfig.baseUrl.toString())
    }

    install(HttpTimeout) {
        requestTimeoutMillis = AAREG_REQUEST_TIMEOUT_MILLIS
        connectTimeoutMillis = AAREG_CONNECT_TIMEOUT_MILLIS
        socketTimeoutMillis = AAREG_SOCKET_TIMEOUT_MILLIS
    }

    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                explicitNulls = false
            },
        )
    }
}
