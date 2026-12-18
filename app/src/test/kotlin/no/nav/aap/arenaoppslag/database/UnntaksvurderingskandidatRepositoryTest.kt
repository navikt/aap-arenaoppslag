package no.nav.aap.arenaoppslag.database

import no.nav.aap.arenaoppslag.modeller.SakId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class UnntaksvurderingskandidatRepositoryTest : H2TestBase("flyway/unntaksvurderingskandidat") {

    private val idag = LocalDate.now()
    private val repository = UnntaksvurderingskandidatRepository(h2)

    @Test
    fun `henter nyeste løpende vedtak i UA eller AU med til-dato i perioden`() {
        val vedtak = repository.hentLøpendeVedtakMedFristIPerioden(idag, idag.plusWeeks(12))

        assertThat(vedtak.map { it.vedtakId }).containsExactlyInAnyOrder(
            3000101, 3000301, 3000401, 3000501, 3000601, 3000701, 3000801,
            3011201, 3001301, 3001401, 3001501, 3001601,
        )
    }

    @Test
    fun `nyeste vedtak uten til-dato utelater personen i stedet for å velge et eldre gyldig vedtak`() {
        val vedtak = repository.hentLøpendeVedtakMedFristIPerioden(idag, idag.plusWeeks(12))

        assertThat(vedtak.map { it.vedtakId }).doesNotContain(3001801, 3001802)
    }

    @Test
    fun `utelater dato én dag etter perioden`() {
        val vedtak = repository.hentLøpendeVedtakMedFristIPerioden(idag, idag.plusWeeks(12))

        assertThat(vedtak.map { it.vedtakId }).doesNotContain(3000201)
    }

    @Test
    fun `velger nyeste vedtak før filtrering på aktivitetsfase`() {
        val vedtak = repository.hentLøpendeVedtakMedFristIPerioden(idag, idag.plusWeeks(12))

        assertThat(vedtak.map { it.vedtakId }).doesNotContain(3001101, 3001102, 3001001)
    }

    @Test
    fun `utelater passerte vedtak og eldre saker`() {
        val vedtak = repository.hentLøpendeVedtakMedFristIPerioden(idag, idag.plusWeeks(12))

        assertThat(vedtak.map { it.vedtakId }).doesNotContain(3000901, 3001201)
    }

    @Test
    fun `utelater vedtak uten til-dato`() {
        val vedtak = repository.hentLøpendeVedtakMedFristIPerioden(idag, idag.plusWeeks(12))

        assertThat(vedtak.map { it.vedtakId }).doesNotContain(3001701)
    }

    @Test
    fun `utelater vedtak med til-dato etter perioden selv om ordinær maksdato er i perioden`() {
        val vedtak = repository.hentLøpendeVedtakMedFristIPerioden(idag, idag.plusWeeks(12))

        assertThat(vedtak.map { it.vedtakId }).doesNotContain(3001901)
    }

    @Test
    fun `mapper saksnummer fra saken og datoer fra vedtaket og maksdato-viewet`() {
        val vedtak = repository.hentLøpendeVedtakMedFristIPerioden(idag, idag.plusWeeks(12))
            .single { it.vedtakId == 3000501 }

        assertThat(vedtak.saksnummer().toString()).isEqualTo("2022-30005")
        assertThat(vedtak.tilDato).isEqualTo(idag.plusDays(40))
        assertThat(vedtak.maxdatoOrdinaer).isEqualTo(idag.minusDays(300))
        assertThat(vedtak.maxdatoUnntak).isEqualTo(idag.plusDays(430))
        assertThat(vedtak.aktivitetsfaseKode).isEqualTo("UA")
    }

    @Test
    fun `henter vedtak for flere saker gruppert per sak`() {
        val vedtakPerSak = VedtakRepository(h2).hentVedtakForSaker(listOf(SakId(30003), SakId(30013), SakId(99999)))

        assertThat(vedtakPerSak.keys).containsExactlyInAnyOrder(SakId(30003), SakId(30013))
        assertThat(vedtakPerSak.getValue(SakId(30003)).map { it.vedtakId }).containsExactlyInAnyOrder(3000301, 3000302)
        assertThat(vedtakPerSak.getValue(SakId(30013)).map { it.vedtaktypeKode }).containsExactlyInAnyOrder("O", "S")
    }

    @Test
    fun `henter ingen vedtak for tom saksliste`() {
        assertThat(VedtakRepository(h2).hentVedtakForSaker(emptyList())).isEmpty()
    }
}
