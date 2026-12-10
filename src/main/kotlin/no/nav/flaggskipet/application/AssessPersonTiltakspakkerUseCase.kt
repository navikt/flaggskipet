package no.nav.flaggskipet.application

import no.nav.flaggskipet.application.port.AaregClient
import no.nav.flaggskipet.domain.assessment.TiltakspakkeAssessment

class AssessPersonTiltakspakkerUseCase(
    private val aaregClient: AaregClient,
    private val assessTiltakspakker: AssessTiltakspakkerUseCase,
) {
    suspend fun execute(personident: String, userToken: String): List<TiltakspakkeAssessment> {
        val orgnumre = aaregClient.getArbeidsstedOrgnumre(personident, userToken).distinct()
        if (orgnumre.isEmpty()) return emptyList()

        return assessTiltakspakker.execute(orgnumre)
    }
}
