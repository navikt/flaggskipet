package no.nav.flaggskipet.infrastructure.clients.texas

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val IDENTITY_PROVIDER_TOKENX = "tokenx"

class TexasClient(
    private val httpClient: HttpClient,
    private val config: TexasConfig,
) {
    suspend fun introspectToken(identityProvider: String, token: String): TexasIntrospectionResponse = httpClient
        .post(config.introspectionEndpoint.toString()) {
            contentType(ContentType.Application.Json)
            setBody(
                TexasIntrospectionRequest(
                    identityProvider = identityProvider,
                    token = token,
                ),
            )
        }.body<TexasIntrospectionResponse>()

    suspend fun exchangeToken(identityProvider: String, target: String, userToken: String): String = httpClient
        .post(config.tokenExchangeEndpoint.toString()) {
            contentType(ContentType.Application.Json)
            setBody(
                TexasTokenExchangeRequest(
                    identityProvider = identityProvider,
                    target = target,
                    userToken = userToken,
                ),
            )
        }.body<TexasTokenResponse>().accessToken
}

@Serializable
internal data class TexasTokenExchangeRequest(
    @SerialName("identity_provider")
    val identityProvider: String,
    val target: String,
    @SerialName("user_token")
    val userToken: String,
)

@Serializable
internal data class TexasTokenResponse(
    @SerialName("access_token")
    val accessToken: String,
) {
    override fun toString() = "TexasTokenResponse(accessToken=***)"
}

@Serializable
internal data class TexasIntrospectionRequest(
    @SerialName("identity_provider")
    val identityProvider: String,
    val token: String,
)

// Texas returns all token claims for an active token. Include only claims used
// by the application; toString omits pid so it cannot leak to logs.
@Serializable
data class TexasIntrospectionResponse(
    val active: Boolean,
    val error: String? = null,
    val acr: String? = null,
    val pid: String? = null,
    @SerialName("client_id")
    val clientId: String? = null,
) {
    override fun toString(): String = "TexasIntrospectionResponse(active=$active, error=$error)"
}
