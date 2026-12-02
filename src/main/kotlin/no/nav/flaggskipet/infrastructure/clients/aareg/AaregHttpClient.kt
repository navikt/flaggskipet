package no.nav.flaggskipet.infrastructure.clients.aareg

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.accept
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable
import no.nav.flaggskipet.application.port.AaregClient
import no.nav.flaggskipet.domain.assessment.Orgnummer
import no.nav.flaggskipet.infrastructure.clients.texas.IDENTITY_PROVIDER_TOKENX
import no.nav.flaggskipet.infrastructure.clients.texas.TexasClient

internal const val ARBEIDSFORHOLD_PATH = "/api/v2/arbeidstaker/arbeidsforhold"
internal const val NAV_PERSONIDENT_HEADER = "Nav-Personident"

private val ORGNUMMER_FORMAT = Regex("""\d{9}""")

internal class AaregHttpClient(
    private val httpClient: HttpClient,
    private val texasClient: TexasClient,
    private val target: String,
) : AaregClient {
    override suspend fun getArbeidsstedOrgnumre(personident: String, userToken: String): List<Orgnummer> {
        val oboToken = texasClient.exchangeToken(IDENTITY_PROVIDER_TOKENX, target, userToken)
        val response = httpClient.get(ARBEIDSFORHOLD_PATH) {
            bearerAuth(oboToken)
            header(NAV_PERSONIDENT_HEADER, personident)
            parameter("arbeidsforholdstatus", "AKTIV,FREMTIDIG")
            parameter("sporingsinformasjon", "false")
            accept(ContentType.Application.Json)
        }

        return when (response.status) {
            HttpStatusCode.OK -> response.body<List<AaregArbeidsforhold>>()
                .filter { it.arbeidssted.type == UNDERENHET }
                .flatMap { it.arbeidssted.identer }
                .filter { it.type == ORGANISASJONSNUMMER && it.ident.matches(ORGNUMMER_FORMAT) }
                .map { it.ident }
                .distinct()

            // Aareg answers 404 for an ident it does not know.
            HttpStatusCode.NotFound -> emptyList()

            // The body is deliberately omitted since it may contain personal data.
            else -> throw IllegalStateException("Aareg responded with ${response.status.value}")
        }
    }
}

private const val UNDERENHET = "Underenhet"
private const val ORGANISASJONSNUMMER = "ORGANISASJONSNUMMER"

@Serializable
private data class AaregArbeidsforhold(
    val arbeidssted: Arbeidssted = Arbeidssted(),
) {
    @Serializable
    data class Arbeidssted(
        val type: String = "",
        val identer: List<Ident> = emptyList(),
    )

    @Serializable
    data class Ident(
        val type: String = "",
        val ident: String = "",
    )
}
