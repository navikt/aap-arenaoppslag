package no.nav.aap.arenaoppslag.kontrakt.apiv1

import java.time.LocalDate

public enum class Kvotetype {
    /**
     * Personen bruker av ordinær kvote. Kandidat for første vurdering av unntak etter § 11-12.
     * Det er [Unntaksvurderingskandidat.maxdatoOrdinaer] som er innen 12 uker.
     */
    ORDINAER,

    /**
     * Personen bruker av unntakskvoten og har kvote igjen. Kandidat for ny vurdering av unntak etter § 11-12.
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
