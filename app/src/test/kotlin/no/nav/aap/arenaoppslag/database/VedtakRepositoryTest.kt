package no.nav.aap.arenaoppslag.database

import no.nav.aap.arenaoppslag.kontrakt.intern.Status
import no.nav.aap.arenaoppslag.modeller.ArenaPersonId
import no.nav.aap.arenaoppslag.modeller.ArenaVedtakRad
import no.nav.aap.arenaoppslag.modeller.Periode
import no.nav.aap.arenaoppslag.modeller.SakId
import no.nav.aap.arenaoppslag.modeller.Saksnummer
import no.nav.aap.arenaoppslag.modeller.VedtakStatus
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.groups.Tuple.tuple
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

class VedtakRepositoryTest : H2TestBase("flyway/minimumtest", "flyway/vedtakrepository") {

    @Test
    fun `henter bare åpne AAP- og 11-5-vedtak uten utfall også når fra-dato mangler`() {
        val vedtak = VedtakRepository(h2).hentVedtakUnderBehandlingEndretSisteHalvår(
            ArenaPersonId(1291),
            LocalDate.of(2025, 12, 1),
        )

        assertThat(vedtak.map { it.vedtakId }).containsExactlyInAnyOrder(12911, 12912)
    }

    @Test
    fun `beholder vedtak med utfall JA og NEI men ikke AVBRUTT`() {
        val vedtak = VedtakRepository(h2).hentVedtakUnderBehandlingEndretSisteHalvår(
            ArenaPersonId(1204),
            LocalDate.of(2025, 2, 1),
        )

        assertThat(vedtak.map { it.vedtakId }).containsExactlyInAnyOrder(12041, 12042)
    }

    @Test
    fun `henter bare vedtak endret mindre enn 26 uker før oppslagsdatoen`() {
        val repository = VedtakRepository(h2)
        val personId = ArenaPersonId(1291)

        assertThat(
            repository.hentVedtakUnderBehandlingEndretSisteHalvår(personId, LocalDate.of(2025, 12, 1))
                .map { it.vedtakId }).containsExactlyInAnyOrder(12911, 12912)
        assertThat(repository.hentVedtakUnderBehandlingEndretSisteHalvår(personId, LocalDate.of(2025, 12, 2)))
            .isEmpty()
        assertThat(repository.hentVedtakUnderBehandlingEndretSisteHalvår(personId, LocalDate.of(2025, 12, 3)))
            .isEmpty()
    }

    @Test
    fun `hentSisteLøpendeVedtakDetalj mapper sakens løpenummer uavhengig av vedtakets`() {
        val vedtak = requireNotNull(VedtakRepository(h2).hentSisteLøpendeVedtakDetalj(ArenaPersonId(1201)))

        assertThat(vedtak.lopenrVedtak).isEqualTo(1)
        assertThat(vedtak.lopenrSak).isEqualTo(17)
        assertThat(vedtak.saksnummer()).isEqualTo(Saksnummer(lopenummerSak = 17, aar = 2025))
    }

    @Test
    fun `hentSisteLøpendeVedtakDetalj støtter null for begge maksdatoer`() {
        val sak = VedtakRepository(h2).hentSisteLøpendeVedtakDetalj(ArenaPersonId(1201))

        assertThat(sak?.vedtakId).isEqualTo(12011)
        assertThat(sak?.maxdatoOrdinaer).isNull()
        assertThat(sak?.maxdatoUnntak).isNull()
    }

    @Test
    fun `hentSisteLøpendeVedtakDetalj finner ikke vedtak med utfall NEI`() {
        val sak = VedtakRepository(h2).hentSisteLøpendeVedtakDetalj(ArenaPersonId(1202))

        assertThat(sak).isNull()
    }

    @Test
    fun `hentSisteLøpendeVedtakDetalj finner vedtak med aktfase UVUP`() {
        val vedtak = requireNotNull(VedtakRepository(h2).hentSisteLøpendeVedtakDetalj(ArenaPersonId(1203)))

        assertThat(vedtak.vedtakId).isEqualTo(12031)
        assertThat(vedtak.aktivitetsfaseKode).isEqualTo("UVUP")
    }

    @Test
    fun `hentSisteLøpendeVedtakDetalj finner ikke vedtak som ikke er iverksatt`() {
        val sak = VedtakRepository(h2).hentSisteLøpendeVedtakDetalj(ArenaPersonId(1204))

        assertThat(sak).isNull()
    }

    @Test
    fun `hentSisteLøpendeVedtakDetalj finner ikke stansvedtak`() {
        val sak = VedtakRepository(h2).hentSisteLøpendeVedtakDetalj(ArenaPersonId(1205))

        assertThat(sak).isNull()
    }

    @Test
    fun `finner siste UA-AU-vedtak på angitt sak`() {
        val repo = VedtakRepository(h2)
        // Brukeren har et UA-vedtak til juni 2025, og deretter et FA-vedtak på en ny sak.
        val personId = ArenaPersonId(1207)
        val sakId = SakId(12007)
        val vedtak = requireNotNull(
            repo.hentSisteKvotebrukendeAapVedtakInnen52Uker(personId, sakId, LocalDate.of(2025, 6, 29))
        )

        // Oppslag på den gamle saken skal finne UA-vedtaket selv om det finnes et nyere FA-vedtak.
        assertThat(vedtak.vedtakId).isEqualTo(12072)
        assertThat(vedtak.sakId).isEqualTo(12007)
        assertThat(vedtak.fraOgMed).isEqualTo(LocalDate.of(2020, 4, 1))
        assertThat(vedtak.maxdatoOrdinaer).isEqualTo(LocalDate.of(2025, 10, 31))
        assertThat(vedtak.maxdatoUnntak).isEqualTo(LocalDate.of(2026, 1, 31))
        assertThat(repo.hentSisteKvotebrukendeAapVedtakInnen52Uker(personId, sakId, LocalDate.of(2025, 6, 30)))
            .isNull()
    }

    @Test
    fun `finner bare AU-UA-vedtak for gitt sak selv om bruker har eldre saker med vedtak`() {
        val repo = VedtakRepository(h2)
        // Det nyeste vedtaket er et FA-vedtak på den nye saken.
        val personId = ArenaPersonId(1207)
        val sisteVedtak = requireNotNull(repo.hentSisteLøpendeVedtakDetalj(personId))

        assertThat(sisteVedtak.sakId).isEqualTo(12008)
        // UA-vedtaket på den gamle saken er innenfor 52-ukersgrensen, men skal ikke gi treff på den nye saken.
        assertThat(
            repo.hentSisteKvotebrukendeAapVedtakInnen52Uker(
                personId,
                sisteVedtak.sakId(),
                LocalDate.of(2025, 6, 29)
            )
        )
            .isNull()
    }

    @Test
    fun `finner ikke AU-UA-vedtak som sluttet for mer enn 52 uker siden`() {
        val repo = VedtakRepository(h2)
        val personId = ArenaPersonId(1207)
        val søknadMottattDato = LocalDate.of(2026, 6, 30)

        assertThat(
            repo.hentSisteKvotebrukendeAapVedtakInnen52Uker(
                personId,
                SakId(12007),
                søknadMottattDato.minusWeeks(52)
            )
        )
            .isNull()
    }

    @Test
    fun `hentGjeldendeAapVedtakForPersonPåDato gjelder fra og med fra-dato til og med til-dato`() {
        val repo = VedtakRepository(h2)
        val personId = ArenaPersonId(1201)

        assertThat(repo.hentGjeldendeAapVedtakForPersonPåDato(personId, LocalDate.of(2024, 12, 31))).isNull()
        assertThat(repo.hentGjeldendeAapVedtakForPersonPåDato(personId, LocalDate.of(2025, 1, 1))?.vedtakId)
            .isEqualTo(12011)
        assertThat(repo.hentGjeldendeAapVedtakForPersonPåDato(personId, LocalDate.of(2026, 1, 1))?.vedtakId)
            .isEqualTo(12011)
        assertThat(repo.hentGjeldendeAapVedtakForPersonPåDato(personId, LocalDate.of(2026, 1, 2))).isNull()
    }

    @Test
    fun `hentGjeldendeAapVedtakForPersonPåDato lar ikke fremtidig forlengelse skjule gjeldende vedtak`() {
        val repo = VedtakRepository(h2)
        val personId = ArenaPersonId(1206)

        assertThat(repo.hentGjeldendeAapVedtakForPersonPåDato(personId, LocalDate.of(2025, 12, 10))?.vedtakId)
            .isEqualTo(12061)
        assertThat(repo.hentGjeldendeAapVedtakForPersonPåDato(personId, LocalDate.of(2026, 1, 1))?.vedtakId)
            .isEqualTo(12062)
        assertThat(repo.hentGjeldendeAapVedtakForPersonPåDato(personId, LocalDate.of(2999, 12, 31))?.vedtakId)
            .isEqualTo(12062)
    }

    @Test
    fun `hentGjeldendeAapVedtakForPersonPåDato utelater avslag, ikke iverksatte vedtak og stans`() {
        val repo = VedtakRepository(h2)
        val dato = LocalDate.of(2025, 6, 1)

        assertThat(repo.hentGjeldendeAapVedtakForPersonPåDato(ArenaPersonId(1202), dato)).isNull()
        assertThat(repo.hentGjeldendeAapVedtakForPersonPåDato(ArenaPersonId(1204), dato)).isNull()
        assertThat(repo.hentGjeldendeAapVedtakForPersonPåDato(ArenaPersonId(1205), dato)).isNull()
    }

    @Test
    fun `hente aktfasePerioder`() {
        val forventetVedtaksperioder = listOf(
            VedtakStatus(
                sakId = "4", Status.IVERK,
                Periode(
                    LocalDate.of(2022, 8, 30),
                    null
                )
            )
        )
        val vedtakRepository = VedtakRepository(h2)
        val alleVedtak = vedtakRepository.hentVedtakStatuser(
            fodselsnr = "nulltildato",
        )

        assertEquals(forventetVedtaksperioder, alleVedtak)
    }

    @Test
    fun `hentVedtakForSak klarer å hente alle vedtak fra databasen`() {
        val vedtakRepository = VedtakRepository(h2)
        val forventetVedtak = ArenaVedtakRad(
            vedtakId = 1234,
            lopenrvedtak = 1,
            statusKode = "IVERK",
            statusNavn = "Iverksatt",
            vedtaktypeKode = "O",
            vedtaktypeNavn = "Ny rettighet",
            aktivitetsfaseKode = "IKKE",
            aktivitetsfaseNavn = "Ikke spesif. aktivitetsfase",
            fraOgMed = LocalDate.of(2022, 8, 30),
            tilDato = LocalDate.of(2023, 8, 30),
            rettighetkode = "AAP",
            rettighetnavn = "Arbeidsavklaringspenger",
            utfallkode = "JA",
            begrunnelse = null,
            saksbehandler = null,
            beslutter = null,
            relatertVedtak = null,
        )

        val alleVedtak = vedtakRepository.hentVedtakForSak(SakId(1))

        assertThat(alleVedtak).containsExactly(forventetVedtak)
    }

    @Test
    fun `hentVedtakForSak returnerer tom liste om det ikke er noen vedtak knyttet til denne saken`() {
        val vedtakRepository = VedtakRepository(h2)
        val alleVedtak = vedtakRepository.hentVedtakForSak(SakId(1919191919))
        assertThat(alleVedtak).isEmpty()
    }

    @Test
    fun `hentVedtakForSak returnerer vedtak med relatertVedtak satt`() {
        val vedtakRepository = VedtakRepository(h2)
        val vedtak = vedtakRepository.hentVedtakForSak(SakId(9))

        assertThat(vedtak).hasSize(1)
        assertThat(vedtak.single().relatertVedtak).isEqualTo(1234)
    }

    @Test
    fun `hentVedtak for person returnerer forventet vedtak`() {
        val vedtakRepository = VedtakRepository(h2)

        val vedtak = vedtakRepository.hentVedtak(ArenaPersonId(1))
        val enesteVedtak = vedtak.single()

        assertThat(enesteVedtak.sakId).isEqualTo("1")
        assertThat(enesteVedtak.statusKode).isEqualTo("IVERK")
        assertThat(enesteVedtak.vedtaktypeKode).isEqualTo("O")
        assertThat(enesteVedtak.fraOgMed).isEqualTo(LocalDate.of(2022, 8, 30))
        assertThat(enesteVedtak.tilDato).isEqualTo(LocalDate.of(2023, 8, 30))
        assertThat(enesteVedtak.rettighetkode).isEqualTo("AAP")
        assertThat(enesteVedtak.utfallkode).isEqualTo("JA")
        assertThat(enesteVedtak.aktivitetsfaseKode).isEqualTo("IKKE")
    }

    @Test
    fun `hentVedtak for person returnerer tom liste når person ikke har vedtak`() {
        val vedtakRepository = VedtakRepository(h2)

        val vedtak = vedtakRepository.hentVedtak((ArenaPersonId(3)))

        assertThat(vedtak).isEmpty()
    }

    @Test
    fun `hentForsteInnvilgetVedtakForSak returnerer det eldste vedtaket med utfallkode JA`() {
        val vedtakRepository = VedtakRepository(h2)

        val vedtak = vedtakRepository.hentForsteInnvilgetVedtakForSak(SakId(3))

        assertThat(vedtak).isNotNull
        assertThat(vedtak?.vedtakId).isEqualTo(27)
        assertThat(vedtak?.fraOgMed).isEqualTo(LocalDate.of(2022, 8, 27))
        assertThat(vedtak?.utfallkode).isEqualTo("JA")
    }

    @Test
    fun `hentForsteInnvilgetVedtakForSak returnerer null når saken ikke finnes`() {
        val vedtakRepository = VedtakRepository(h2)

        val vedtak = vedtakRepository.hentForsteInnvilgetVedtakForSak(SakId(1919191919))

        assertThat(vedtak).isNull()
    }

    @Test
    fun `hentVedtak for person returnerer alle vedtak for person uten filtrering`() {
        val vedtakRepository = VedtakRepository(h2)

        val vedtak = vedtakRepository.hentVedtak(ArenaPersonId(5))

        assertThat(vedtak).hasSize(5)
        assertThat(vedtak).extracting(
            "statusKode",
            "vedtaktypeKode",
            "rettighetkode",
            "utfallkode"
        ).containsExactlyInAnyOrder(
            tuple("KONT", "O", "AAP", "JA"),
            tuple("IVERK", "N", "AAP", "JA"),
            tuple("IVERK", "O", "AAP", "NEI"),
            tuple("IVERK", "O", "AAP", "JA"),
            tuple("IVERK", "O", "OOP", "JA"),
        )
    }


}
