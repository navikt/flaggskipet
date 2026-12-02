package no.nav.flaggskipet.application.port

import no.nav.flaggskipet.domain.assessment.Orgnummer

interface AaregClient {
    // userToken is the person's own token; Aareg only returns that person's arbeidsforhold.
    suspend fun getArbeidsstedOrgnumre(personident: String, userToken: String): List<Orgnummer>
}
