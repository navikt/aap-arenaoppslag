package no.nav.aap.arenaoppslag.modeller

import no.nav.aap.arenaoppslag.kontrakt.apiv1.SamordningSisteVedtak
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SamordningVedtakStatus
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class ArenaVedtakMedMaxdatoTest {
    private val tilDato = LocalDate.of(2025, 12, 31)
    private val ordinærMaksdato = tilDato
    private val unntaksMaksdato = LocalDate.of(2027, 3, 1)

    private val vedtak = ArenaVedtakMedMaxdato(
        sakId = 42,
        vedtakId = 101,
        opprettetAar = 2025,
        lopenrVedtak = 3,
        lopenrSak = 7,
        statusKode = "IVERK",
        vedtaktypeKode = "O",
        aktivitetsfaseKode = "UA",
        fraOgMed = LocalDate.of(2025, 1, 1),
        tilDato = tilDato,
        rettighetkode = "AAP",
        utfallkode = "JA",
        maxdatoUnntak = null,
        maxdatoOrdinaer = ordinærMaksdato,
    )

    @Test
    fun `tilSamordningResponse mapper løpende vedtak med ordinær maksdato`() {
        assertThat(vedtak.tilSamordningResponse().sisteAktuelleVedtak).isEqualTo(
            SamordningSisteVedtak(
                vedtakId = 101,
                saknummer = Saksnummer(7, 2025).toString(),
                maksdato = ordinærMaksdato,
                status = SamordningVedtakStatus.LØPENDE,
                harForlengelseEtter11_12 = false,
                vedtakTil = tilDato,
            )
        )
    }

    @Test
    fun `tilSamordningResponse foretrekker unntaksmaksdato og setter forlengelse ved innvilget 11-12`() {
        val sisteVedtak = vedtak.copy(
            tilDato = unntaksMaksdato,
            maxdatoUnntak = unntaksMaksdato,
            unntaksvilkaarInnvilget = true,
        ).tilSamordningResponse().sisteAktuelleVedtak

        assertThat(sisteVedtak?.maksdato).isEqualTo(unntaksMaksdato)
        assertThat(sisteVedtak?.harForlengelseEtter11_12).isTrue()
    }

    @Test
    fun `tilSamordningResponse gir ikke forlengelse når 11-12 er avslått`() {
        val sisteVedtak = vedtak.copy(unntaksvilkaarInnvilget = false).tilSamordningResponse().sisteAktuelleVedtak

        assertThat(sisteVedtak?.harForlengelseEtter11_12).isFalse()
    }

    @Test
    fun `tilSamordningResponse gir status AVSLUTTET for avsluttet vedtak`() {
        val sisteVedtak = vedtak.copy(statusKode = "AVSLU").tilSamordningResponse().sisteAktuelleVedtak

        assertThat(sisteVedtak?.status).isEqualTo(SamordningVedtakStatus.AVSLUTTET)
        assertThat(sisteVedtak?.maksdato).isEqualTo(ordinærMaksdato)
    }

    @Test
    fun `tilSamordningResponse gir ikke maksdato når tilDato avviker fra maksdato`() {
        val avvikendeDatoer = listOf(
            ordinærMaksdato.minusYears(2),
            ordinærMaksdato.minusDays(1),
            ordinærMaksdato.plusDays(1),
            null,
        )

        for (avvikendeDato in avvikendeDatoer) {
            val sisteVedtak = vedtak.copy(tilDato = avvikendeDato).tilSamordningResponse().sisteAktuelleVedtak

            assertThat(sisteVedtak?.maksdato).describedAs("tilDato=$avvikendeDato").isNull()
            assertThat(sisteVedtak?.vedtakTil).isEqualTo(avvikendeDato)
        }
    }

    @Test
    fun `tilSamordningResponse gir ikke maksdato når vedtaket slutter på ordinær maksdato før unntaksmaksdato`() {
        val sisteVedtak = vedtak.copy(maxdatoUnntak = unntaksMaksdato).tilSamordningResponse().sisteAktuelleVedtak

        assertThat(sisteVedtak?.maksdato).isNull()
        assertThat(sisteVedtak?.vedtakTil).isEqualTo(ordinærMaksdato)
    }
}
