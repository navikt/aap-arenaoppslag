package no.nav.aap.arenaoppslag.kontrakt.apiv1

import java.time.LocalDate

public enum class Kvotetype {
    /**
     * Ingen 11-12-vurdering er gjort. Kandidat for vurdering av unntak etter § 11-12.
     * Det er [Unntaksvurderingskandidat.maxdatoOrdinaer] som er innen 12 uker.
     */
    ORDINAER,

    /**
     * Unntak er innvilget, men gjeldende vedtak går ikke til [Unntaksvurderingskandidat.maxdatoUnntak].
     * Kandidat for ny vurdering av unntak etter § 11-12 for å forlenge vedtaket.
     * Det er [GjeldendeVedtak.tilDato] som er innen 12 uker.
     */
    UNNTAK,
}

/**
 * Maksdatoene gjelder [gjeldendeVedtak].
 */
public data class Unntaksvurderingskandidat(
    val saksnummer: String,
    val kvotetype: Kvotetype,
    val maxdatoOrdinaer: LocalDate,
    val maxdatoUnntak: LocalDate?,
    val gjeldendeVedtak: GjeldendeVedtak,
)

/**
 * @property statuskode Vedtakstatuskode i Arena, IVERK eller AVSLU.
 */
public data class GjeldendeVedtak(
    val vedtakId: Int,
    val statuskode: String,
    val fraDato: LocalDate,
    val tilDato: LocalDate,
)

public data class UnntaksvurderingskandidaterResponse(
    val kandidater: List<Unntaksvurderingskandidat>,
)
