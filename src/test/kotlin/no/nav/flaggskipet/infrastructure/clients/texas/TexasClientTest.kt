package no.nav.flaggskipet.infrastructure.clients.texas

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteReadChannel
import kotlinx.serialization.json.Json
import java.net.URI

class TexasClientTest :
    FunSpec({
        val config = TexasConfig(
            introspectionEndpoint = URI("http://localhost:3000/api/v1/introspect"),
            tokenExchangeEndpoint = URI("http://localhost:3000/api/v1/token/exchange"),
        )

        test("introspectToken posts identity_provider and token as JSON and maps active response") {
            val mockEngine = MockEngine { request ->
                request.method shouldBe HttpMethod.Post
                request.url.toString() shouldBe "http://localhost:3000/api/v1/introspect"
                request.body.contentType shouldBe ContentType.Application.Json
                with(request.body.toByteArray().decodeToString()) {
                    shouldContain(""""identity_provider":"tokenx"""")
                    shouldContain(""""token":"et-token"""")
                }

                respond(
                    content = ByteReadChannel(
                        """
                        {
                          "active": true,
                          "acr": "Level4",
                          "client_id": "dev-gcp:team-esyfo:syfo-oppfolgingsplan-frontend",
                          "pid": "01010012345"
                        }
                        """.trimIndent(),
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
            val client = TexasClient(httpClient = createTestHttpClient(mockEngine), config = config)

            val introspection = client.introspectToken(IDENTITY_PROVIDER_TOKENX, "et-token")

            introspection shouldBe TexasIntrospectionResponse(
                active = true,
                acr = "Level4",
                pid = "01010012345",
                clientId = "dev-gcp:team-esyfo:syfo-oppfolgingsplan-frontend",
            )
            introspection.toString() shouldNotContain "01010012345"
        }

        test("exchangeToken posts identity_provider, target and user_token and returns access_token") {
            val mockEngine = MockEngine { request ->
                request.method shouldBe HttpMethod.Post
                request.url.toString() shouldBe "http://localhost:3000/api/v1/token/exchange"
                with(request.body.toByteArray().decodeToString()) {
                    shouldContain(""""identity_provider":"tokenx"""")
                    shouldContain(""""target":"dev-fss:arbeidsforhold:aareg-services-nais"""")
                    shouldContain(""""user_token":"bruker-token"""")
                }

                respond(
                    content = ByteReadChannel("""{"access_token":"obo-token","expires_in":3599,"token_type":"Bearer"}"""),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
            val client = TexasClient(httpClient = createTestHttpClient(mockEngine), config = config)

            client.exchangeToken(
                IDENTITY_PROVIDER_TOKENX,
                "dev-fss:arbeidsforhold:aareg-services-nais",
                "bruker-token",
            ) shouldBe "obo-token"
        }

        test("introspectToken maps inactive response with error message") {
            val client = TexasClient(
                httpClient = createTestHttpClient(
                    MockEngine {
                        respond(
                            content = ByteReadChannel("""{"active": false, "error": "token is expired"}"""),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                        )
                    },
                ),
                config = config,
            )

            client.introspectToken(IDENTITY_PROVIDER_TOKENX, "utløpt-token") shouldBe TexasIntrospectionResponse(
                active = false,
                error = "token is expired",
            )
        }
    })

private fun createTestHttpClient(mockEngine: MockEngine): HttpClient = HttpClient(mockEngine) {
    expectSuccess = true

    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                explicitNulls = false
            },
        )
    }
}
