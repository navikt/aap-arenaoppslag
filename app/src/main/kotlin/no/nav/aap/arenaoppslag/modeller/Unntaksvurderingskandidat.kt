package no.nav.aap.arenaoppslag.modeller

import no.nav.aap.arenaoppslag.kontrakt.apiv1.Kvotetype
import java.time.LocalDate
import no.nav.aap.arenaoppslag.kontrakt.apiv1.GjeldendeVedtak as GjeldendeVedtakKontrakt
import no.nav.aap.arenaoppslag.kontrakt.apiv1.Unntaksvurderingskandidat as UnntaksvurderingskandidatKontrakt

data class Unntaksvurderingskandidat(
    val saksnummer: Saksnummer,
    val kvotetype: Kvotetype,
    val maxdatoOrdinaer: LocalDate,
    val maxdatoUnntak: LocalDate?,
    val gjeldendeVedtak: GjeldendeVedtak,
) {
    /** Datoen som gjorde personen til kandidat, se [Kvotetype]. */
    val utløsendeDato: LocalDate
        get() = when (kvotetype) {
            Kvotetype.ORDINAER -> maxdatoOrdinaer
            Kvotetype.UNNTAK -> gjeldendeVedtak.tilDato
        }

    fun tilKontrakt() = UnntaksvurderingskandidatKontrakt(
        saksnummer = saksnummer.toString(),
        kvotetype = kvotetype,
        maxdatoOrdinaer = maxdatoOrdinaer,
        maxdatoUnntak = maxdatoUnntak,
        gjeldendeVedtak = gjeldendeVedtak.tilKontrakt(),
    )

    data class GjeldendeVedtak(
        val vedtakId: Int,
        val statuskode: String,
        val fraDato: LocalDate,
        val tilDato: LocalDate,
    ) {
        fun tilKontrakt() = GjeldendeVedtakKontrakt(
            vedtakId = vedtakId,
            statuskode = statuskode,
            fraDato = fraDato,
            tilDato = tilDato,
        )
    }

    companion object {
        /** Gir null hvis vedtaket mangler fra-dato, til-dato eller ordinær maksdato. */
        fun fra(vedtak: ArenaVedtakMedMaxdato, kvotetype: Kvotetype): Unntaksvurderingskandidat? {
            val fraDato = vedtak.fraOgMed
            val tilDato = vedtak.tilDato
            val maxdatoOrdinaer = vedtak.maxdatoOrdinaer
            if (fraDato == null || tilDato == null || maxdatoOrdinaer == null) return null

            return Unntaksvurderingskandidat(
                saksnummer = vedtak.saksnummer(),
                kvotetype = kvotetype,
                maxdatoOrdinaer = maxdatoOrdinaer,
                maxdatoUnntak = vedtak.maxdatoUnntak,
                gjeldendeVedtak = GjeldendeVedtak(
                    vedtakId = vedtak.vedtakId,
                    statuskode = vedtak.statusKode,
                    fraDato = fraDato,
                    tilDato = tilDato,
                ),
            )
        }
    }
}
