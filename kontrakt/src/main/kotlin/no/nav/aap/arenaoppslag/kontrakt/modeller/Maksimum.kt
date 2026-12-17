package no.nav.aap.arenaoppslag.kontrakt.modeller

import java.time.LocalDate

public data class Maksimum(
    val vedtak: List<Vedtak>,
)

/**
 * @property dagsats Dagsats uten barnetillegg før samordning. Kommer fra dagsmbt i vedtaksfakta.
 * @property vedtaksdato fra_dato fra vedtaks-tabellen.
 * @property status vedtakstatuskode
 * @property rettighetsType Aktivitetsfasekode (aktfasekode).
 * @property barnetillegg Barnetillegg som er registrert på vedtaket. Fra vedtaksfakta-tabellen.
 */
public data class Vedtak(
    val vedtaksId: String,
    val utbetaling: List<UtbetalingMedMer>,
    val dagsats: Int,
    val status: String,
    val utfallkode: String?,
    val saksnummer: String,
    val vedtaksdato: LocalDate?,
    val vedtaksTypeKode: String,
    val vedtaksTypeNavn: String,
    val periode: Periode,
    val rettighetsType: String,
    val beregningsgrunnlag: Int,
    val barnMedStonad: Int,
    val barnetillegg: Int,
    @Deprecated("Alltid null. Vil fjernes.")
    val barnetilleggsats: Int = 0,
    val justertG: String?,
    val lopenrvedtak: Int? = null,
    val relatertVedtak: Int? = null,
)

/**
 * @param barnetillegg Totalt barnetillegg.
 * @property dagsats Dagsats med barnetillegg.
 */
public data class UtbetalingMedMer(
    val reduksjon: Reduksjon? = null,
    val utbetalingsgrad: Int? = null,
    val periode: Periode,
    val belop: Int,
    val dagsats: Int,
    val barnetillegg: Int,
)


public data class Reduksjon(
    val timerArbeidet: Double,
    val annenReduksjon: AnnenReduksjon
)

public data class AnnenReduksjon(
    val sykedager: Float?,
    val sentMeldekort: Boolean?,
    val fraver: Float?
)