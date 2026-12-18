package no.nav.aap.arenaoppslag.kontrakt.apiv1

public data class LopendeVedtakResponse(
    val harLopendeVedtak: Boolean,
) {
    public companion object {
        public val ja: LopendeVedtakResponse = LopendeVedtakResponse(true)
        public val nei: LopendeVedtakResponse = LopendeVedtakResponse(false)
    }
}
