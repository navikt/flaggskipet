package no.nav.flaggskipet.infrastructure.clients.aareg

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteReadChannel
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.serialization.json.Json
import no.nav.flaggskipet.infrastructure.clients.texas.IDENTITY_PROVIDER_TOKENX
import no.nav.flaggskipet.infrastructure.clients.texas.TexasClient

private const val PERSONIDENT = "01010012345"
private const val TARGET = "dev-fss:arbeidsforhold:aareg-services-nais"

class HttpClientImplTest :
    FunSpec({
        test("sends the OBO token and personident, and returns orgnumre for underenheter only") {
            val mockEngine = MockEngine { request ->
                request.method shouldBe HttpMethod.Get
                request.url.encodedPath shouldBe ARBEIDSFORHOLD_PATH
                request.headers[HttpHeaders.Authorization] shouldBe "Bearer obo-token"
                request.headers[NAV_PERSONIDENT_HEADER] shouldBe PERSONIDENT
                request.url.parameters["arbeidsforholdstatus"] shouldBe "AKTIV,FREMTIDIG"

                respondJson(
                    """
                    [
                      { "arbeidssted": { "type": "Underenhet", "identer": [{ "type": "ORGANISASJONSNUMMER", "ident": "313644480" }] } },
                      { "arbeidssted": { "type": "Underenhet", "identer": [{ "type": "ORGANISASJONSNUMMER", "ident": "313644480" }] } },
                      { "arbeidssted": { "type": "Underenhet", "identer": [{ "type": "ORGANISASJONSNUMMER", "ident": "312864606" }] } },
                      { "arbeidssted": { "type": "Person", "identer": [
                        { "type": "AKTORID", "ident": "1000012345678", "gjeldende": true },
                        { "type": "FOLKEREGISTERIDENT", "ident": "10987654321", "gjeldende": true }
                      ] } }
                    ]
                    """.trimIndent(),
                )
            }

            client(mockEngine).getArbeidsstedOrgnumre(PERSONIDENT, "bruker-token") shouldBe
                listOf("313644480", "312864606")
        }

        test("unknown ident (404) returns no orgnumre") {
            val mockEngine = MockEngine { respond(ByteReadChannel(""), HttpStatusCode.NotFound) }

            client(mockEngine).getArbeidsstedOrgnumre(PERSONIDENT, "bruker-token") shouldBe emptyList()
        }

        test("other error statuses throw without the response body") {
            val mockEngine = MockEngine {
                respond(
                    content = ByteReadChannel("""{"meldinger":["Feil for $PERSONIDENT"]}"""),
                    status = HttpStatusCode.Forbidden,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }

            shouldThrow<IllegalStateException> {
                client(mockEngine).getArbeidsstedOrgnumre(PERSONIDENT, "bruker-token")
            }.message!! shouldNotContain PERSONIDENT
        }
    })

private fun client(mockEngine: MockEngine): AaregHttpClient {
    val texasClient = mockk<TexasClient>()
    coEvery { texasClient.exchangeToken(IDENTITY_PROVIDER_TOKENX, TARGET, "bruker-token") } returns "obo-token"

    return AaregHttpClient(
        httpClient = HttpClient(mockEngine) {
            expectSuccess = false
            defaultRequest { url("https://aareg-services.intern.dev.nav.no") }
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        },
        texasClient = texasClient,
        target = TARGET,
    )
}

private fun MockRequestHandleScope.respondJson(json: String) = respond(
    content = ByteReadChannel(json),
    status = HttpStatusCode.OK,
    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
)
