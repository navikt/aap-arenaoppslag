package no.nav.aap.arenaoppslag.service

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import no.nav.aap.arenaoppslag.database.UnntaksvurderingskandidatRepository
import no.nav.aap.arenaoppslag.database.VedtakRepository
import no.nav.aap.arenaoppslag.database.VedtakfaktaRepository
import no.nav.aap.arenaoppslag.kontrakt.apiv1.Kvotetype
import no.nav.aap.arenaoppslag.modeller.ArenaVedtakMedDetaljer
import no.nav.aap.arenaoppslag.modeller.ArenaVedtakMedMaxdato
import no.nav.aap.arenaoppslag.modeller.ArenaVedtakRad
import no.nav.aap.arenaoppslag.modeller.ArenaVedtakfakta
import no.nav.aap.arenaoppslag.modeller.SakId
import no.nav.aap.arenaoppslag.modeller.Saksnummer
import no.nav.aap.arenaoppslag.modeller.Unntaksvurderingskandidat
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

class UnntaksvurderingskandidatServiceTest {
    private val idag = LocalDate.of(2026, 12, 1)
    private val sisteDagIVinduet = idag.plusDays(84)
    private val vindu = idag..sisteDagIVinduet
    private val oslo = ZoneId.of("Europe/Oslo")

    private val unntaksvurderingskandidatRepository = mockk<UnntaksvurderingskandidatRepository>()
    private val vedtakRepository = mockk<VedtakRepository>()
    private val vedtakfaktaRepository = mockk<VedtakfaktaRepository>()
    private val service = UnntaksvurderingskandidatService(
        unntaksvurderingskandidatRepository,
        vedtakRepository,
        vedtakfaktaRepository,
        Dispatchers.Unconfined,
        Clock.fixed(idag.atStartOfDay(oslo).toInstant(), oslo),
    )

    private val logger = LoggerFactory.getLogger(UnntaksvurderingskandidatService::class.java) as Logger
    private val opprinneligLoggnivå = logger.level
    private val logg = ListAppender<ILoggingEvent>()

    @BeforeEach
    fun setup() {
        logg.start()
        logger.level = Level.WARN
        logger.addAppender(logg)
    }

    @AfterEach
    fun tearDown() {
        logger.detachAppender(logg)
        logger.level = opprinneligLoggnivå
    }

    @Test
    fun `ordinær maksdato innenfor vinduet gir ORDINAER med vedtakId og datoene fra løpende vedtak`() {
        val maxdato = idag.plusDays(30)
        val tilDato = idag.plusDays(10)

        val kandidat = service.klassifiser(
            løpende(tilDato = tilDato, maxdatoOrdinaer = maxdato), emptyList(), emptyList(), vindu
        )

        assertThat(kandidat).isEqualTo(
            Unntaksvurderingskandidat(
                saksnummer = Saksnummer(17, 2023),
                kvotetype = Kvotetype.ORDINAER,
                maxdatoOrdinaer = maxdato,
                maxdatoUnntak = idag.plusDays(760),
                gjeldendeVedtak = Unntaksvurderingskandidat.GjeldendeVedtak(
                    vedtakId = 1,
                    statuskode = "IVERK",
                    fraDato = idag.minusDays(700),
                    tilDato = tilDato,
                ),
            )
        )
    }

    @Test
    fun `løpende vedtak uten til-dato er ikke med og logger advarsel`() {
        for (fakta in listOf(emptyList(), listOf(unntakaap("J")))) {
            logg.list.clear()

            val kandidat = service.klassifiser(løpende(tilDato = null), fakta, emptyList(), vindu)

            assertThat(kandidat).describedAs(fakta.toString()).isNull()
            assertThat(logg.list.map { it.formattedMessage }).describedAs(fakta.toString()).anySatisfy {
                assertThat(it).contains("løpende vedtak uten til-dato").contains("SakId=42").contains("vedtakId=1")
            }
        }
    }

    @Test
    fun `innvilget unntak uten ordinær maksdato er ikke med og logger advarsel`() {
        val løpende = løpende(tilDato = idag.plusDays(40), maxdatoOrdinaer = null, maxdatoUnntak = idag.plusDays(400))

        val kandidat = service.klassifiser(løpende, listOf(unntakaap("J")), emptyList(), vindu)

        assertThat(kandidat).isNull()
        assertThat(logg.list.map { it.formattedMessage }).anySatisfy {
            assertThat(it).contains("mangler fra-dato, til-dato eller ordinær maksdato").contains("vedtakId=1")
        }
    }

    @Test
    fun `til-dato i vinduet gir ikke ORDINAER når ordinær maksdato er senere`() {
        val løpende = løpende(tilDato = idag.plusDays(10), maxdatoOrdinaer = sisteDagIVinduet.plusDays(1))

        assertThat(service.klassifiser(løpende, emptyList(), emptyList(), vindu)).isNull()
    }

    @Test
    fun `ordinær maksdato på første og siste dag i vinduet er med`() {
        for (frist in listOf(idag, sisteDagIVinduet)) {
            val kandidat = service.klassifiser(løpende(tilDato = frist, maxdatoOrdinaer = frist), emptyList(), emptyList(), vindu)

            assertThat(kandidat?.kvotetype).describedAs(frist.toString()).isEqualTo(Kvotetype.ORDINAER)
        }
    }

    @Test
    fun `ordinær maksdato utenfor vinduet er ikke med`() {
        for (frist in listOf(idag.minusDays(1), sisteDagIVinduet.plusDays(1))) {
            val kandidat = service.klassifiser(løpende(maxdatoOrdinaer = frist), emptyList(), emptyList(), vindu)

            assertThat(kandidat).describedAs(frist.toString()).isNull()
        }
    }

    @Test
    fun `mangler ordinær maksdato er ikke med`() {
        assertThat(service.klassifiser(løpende(maxdatoOrdinaer = null), emptyList(), emptyList(), vindu)).isNull()
    }

    @Test
    fun `annen aktivitetsfase enn UA og AU er ikke med`() {
        for (fase in listOf("FA", "SPE", "UVUP", "IKKE")) {
            val kandidat = service.klassifiser(løpende(aktivitetsfase = fase), emptyList(), emptyList(), vindu)

            assertThat(kandidat).describedAs(fase).isNull()
        }
    }

    @Test
    fun `AU gir kandidat på lik linje med UA`() {
        val kandidat = service.klassifiser(løpende(aktivitetsfase = "AU"), emptyList(), emptyList(), vindu)

        assertThat(kandidat?.kvotetype).isEqualTo(Kvotetype.ORDINAER)
    }

    @Test
    fun `avslått unntak på løpende vedtak er ikke med`() {
        val kandidat = service.klassifiser(løpende(), listOf(unntakaap("N")), emptyList(), vindu)

        assertThat(kandidat).isNull()
    }

    @Test
    fun `innvilget unntak med til-dato før maksdato for unntak gir UNNTAK med vedtakId og datoene fra løpende vedtak`() {
        val tilDato = idag.plusDays(40)
        val løpende = løpende(tilDato = tilDato, maxdatoOrdinaer = idag.minusDays(300), maxdatoUnntak = idag.plusDays(400))

        val kandidat = service.klassifiser(løpende, listOf(unntakaap("J")), emptyList(), vindu)

        assertThat(kandidat).isEqualTo(
            Unntaksvurderingskandidat(
                saksnummer = Saksnummer(17, 2023),
                kvotetype = Kvotetype.UNNTAK,
                maxdatoOrdinaer = idag.minusDays(300),
                maxdatoUnntak = idag.plusDays(400),
                gjeldendeVedtak = Unntaksvurderingskandidat.GjeldendeVedtak(
                    vedtakId = 1,
                    statuskode = "IVERK",
                    fraDato = idag.minusDays(700),
                    tilDato = tilDato,
                ),
            )
        )
    }

    @Test
    fun `innvilget unntak der vedtaket går til maksdato for unntak er siste periode og ikke med`() {
        for (maxdatoUnntak in listOf(idag.plusDays(40), idag.plusDays(39))) {
            val løpende = løpende(tilDato = idag.plusDays(40), maxdatoUnntak = maxdatoUnntak)

            val kandidat = service.klassifiser(løpende, listOf(unntakaap("J")), emptyList(), vindu)

            assertThat(kandidat).describedAs(maxdatoUnntak.toString()).isNull()
        }
    }

    @Test
    fun `innvilget unntak med til-dato utenfor vinduet er ikke med`() {
        val løpende = løpende(tilDato = sisteDagIVinduet.plusDays(1), maxdatoUnntak = idag.plusDays(400))

        assertThat(service.klassifiser(løpende, listOf(unntakaap("J")), emptyList(), vindu)).isNull()
    }

    @Test
    fun `innvilget unntak bruker til-dato selv om ordinær maksdato er i vinduet`() {
        val løpende = løpende(
            tilDato = sisteDagIVinduet.plusDays(1),
            maxdatoOrdinaer = idag.plusDays(10),
            maxdatoUnntak = idag.plusDays(400),
        )

        assertThat(service.klassifiser(løpende, listOf(unntakaap("J")), emptyList(), vindu)).isNull()
    }

    @Test
    fun `innvilget unntak uten maksdato for unntak er ikke med og logger advarsel`() {
        val løpende = løpende(tilDato = idag.plusDays(40), maxdatoUnntak = null)

        val kandidat = service.klassifiser(løpende, listOf(unntakaap("J")), emptyList(), vindu)

        assertThat(kandidat).isNull()
        assertThat(logg.list.map { it.formattedMessage }).anySatisfy {
            assertThat(it).contains("innvilget unntak uten maksdato for unntak").contains("SakId=42")
        }
    }

    @Test
    fun `vurdering registrert på vedtak etter løpende vedtak utelater personen uansett utfall`() {
        val tilDato = idag.plusDays(20)
        for (vedtakstype in listOf(eget11_12Vedtak(tilDato.plusDays(1)), stans11_12Vedtak(tilDato.plusDays(1)))) {
            for (utfall in listOf("J", "N")) {
                val vedtak = vedtakstype.copy(fakta = listOf(unntakaap(utfall)))

                val kandidat = service.klassifiser(løpende(tilDato = tilDato), emptyList(), listOf(vedtak), vindu)

                assertThat(kandidat).describedAs("${vedtak.vedtaktypeKode}/$utfall").isNull()
            }
        }
    }

    @Test
    fun `ny vurdering registrert frem i tid utelater person i første unntaksperiode`() {
        val tilDato = idag.plusDays(40)
        val løpende = løpende(tilDato = tilDato, maxdatoUnntak = idag.plusDays(400))
        val nyVurdering = eget11_12Vedtak(tilDato.plusDays(1)).copy(fakta = listOf(unntakaap("J")))

        assertThat(service.klassifiser(løpende, listOf(unntakaap("J")), listOf(nyVurdering), vindu)).isNull()
    }

    @Test
    fun `11-12-vedtak uten vurdering i vedtakfakta utelater ikke personen`() {
        val tilDato = idag.plusDays(20)

        val kandidat = service.klassifiser(
            løpende(tilDato = tilDato), emptyList(), listOf(eget11_12Vedtak(tilDato.plusDays(1))), vindu
        )

        assertThat(kandidat?.kvotetype).isEqualTo(Kvotetype.ORDINAER)
    }

    @Test
    fun `ugyldiggjort 11-12-vedtak utelater ikke personen`() {
        val tilDato = idag.plusDays(20)
        val ugyldig = eget11_12Vedtak(tilDato.plusDays(10)).copy(
            tilDato = tilDato.plusDays(5),
            fakta = listOf(unntakaap("N")),
        )

        val kandidat = service.klassifiser(løpende(tilDato = tilDato), emptyList(), listOf(ugyldig), vindu)

        assertThat(kandidat?.kvotetype).isEqualTo(Kvotetype.ORDINAER)
    }

    @Test
    fun `stans i løpende periode utelater personen`() {
        val stans = stans11_12Vedtak(idag.minusDays(10)).copy(tilDato = null)

        assertThat(service.klassifiser(løpende(), emptyList(), listOf(stans), vindu)).isNull()
    }

    @Test
    fun `stans som starter samme dag som løpende vedtak utelater personen`() {
        val stans = stans11_12Vedtak(idag.minusDays(700)).copy(tilDato = null)

        assertThat(service.klassifiser(løpende(), emptyList(), listOf(stans), vindu)).isNull()
    }

    @Test
    fun `stans før løpende vedtak startet utelater ikke personen`() {
        val stans = stans11_12Vedtak(idag.minusDays(800)).copy(tilDato = idag.minusDays(790))

        assertThat(service.klassifiser(løpende(), emptyList(), listOf(stans), vindu)?.kvotetype)
            .isEqualTo(Kvotetype.ORDINAER)
    }

    @Test
    fun `henter kandidater med fakta for løpende vedtak og 11-12-vedtak i saken, sortert på utløsende dato`() {
        val senere = løpende(sakId = 42, vedtakId = 1, lopenrSak = 17, tilDato = idag.plusDays(60), maxdatoOrdinaer = idag.plusDays(60))
        val tidligere = løpende(sakId = 43, vedtakId = 3, lopenrSak = 18, tilDato = idag.plusDays(30), maxdatoOrdinaer = idag.plusDays(30))
        val vurdering = vedtakRad(vedtakId = 2, vedtaktype = "O", utfall = "NEI", fraOgMed = idag.plusDays(61))
        val ordinærtVedtak = vedtakRad(vedtakId = 4, vedtaktype = "O", utfall = "JA", fraOgMed = idag.minusDays(700))

        every { unntaksvurderingskandidatRepository.hentLøpendeVedtakMedFristIPerioden(idag, sisteDagIVinduet) } returns
                listOf(senere, tidligere)
        every { vedtakRepository.hentVedtakForSaker(listOf(SakId(42), SakId(43))) } returns mapOf(
            SakId(42) to listOf(vurdering),
            SakId(43) to listOf(ordinærtVedtak),
        )
        every { vedtakfaktaRepository.hentForVedtakIder(listOf(1, 2, 3)) } returns emptyMap()

        val kandidater = runBlocking { service.hentKandidater() }

        assertThat(kandidater.map { it.saksnummer.toString() }).containsExactly("2023-18", "2023-17")
        verify(exactly = 1) { vedtakfaktaRepository.hentForVedtakIder(listOf(1, 2, 3)) }
    }

    @Test
    fun `henter ingenting mer når ingen løpende vedtak er i vinduet`() {
        every { unntaksvurderingskandidatRepository.hentLøpendeVedtakMedFristIPerioden(idag, sisteDagIVinduet) } returns emptyList()

        assertThat(runBlocking { service.hentKandidater() }).isEmpty()
        verify(exactly = 0) { vedtakRepository.hentVedtakForSaker(any()) }
        verify(exactly = 0) { vedtakfaktaRepository.hentForVedtakIder(any()) }
    }

    private fun løpende(
        sakId: Int = 42,
        vedtakId: Int = 1,
        lopenrSak: Int = 17,
        aktivitetsfase: String = "UA",
        tilDato: LocalDate? = idag.plusDays(30),
        maxdatoOrdinaer: LocalDate? = idag.plusDays(30),
        maxdatoUnntak: LocalDate? = idag.plusDays(760),
    ) = ArenaVedtakMedMaxdato(
        sakId = sakId,
        vedtakId = vedtakId,
        opprettetAar = 2023,
        lopenrVedtak = 1,
        lopenrSak = lopenrSak,
        statusKode = "IVERK",
        vedtaktypeKode = "O",
        aktivitetsfaseKode = aktivitetsfase,
        fraOgMed = idag.minusDays(700),
        tilDato = tilDato,
        rettighetkode = "AAP",
        utfallkode = "JA",
        maxdatoUnntak = maxdatoUnntak,
        maxdatoOrdinaer = maxdatoOrdinaer,
    )

    private fun vedtakRad(vedtakId: Int, vedtaktype: String, utfall: String, fraOgMed: LocalDate) = ArenaVedtakRad(
        vedtakId = vedtakId,
        lopenrvedtak = vedtakId,
        statusKode = "IVERK",
        statusNavn = "Iverksatt",
        vedtaktypeKode = vedtaktype,
        vedtaktypeNavn = vedtaktype,
        aktivitetsfaseKode = "UA",
        aktivitetsfaseNavn = "Under arbeidsavklaring",
        fraOgMed = fraOgMed,
        tilDato = fraOgMed.plusDays(30),
        rettighetkode = "AAP",
        rettighetnavn = "AAP",
        utfallkode = utfall,
        begrunnelse = null,
        saksbehandler = null,
        beslutter = null,
        relatertVedtak = null,
    )

    private fun eget11_12Vedtak(fraOgMed: LocalDate): ArenaVedtakMedDetaljer =
        vedtakRad(vedtakId = 2, vedtaktype = "O", utfall = "NEI", fraOgMed = fraOgMed).medFakta(emptyList())

    private fun stans11_12Vedtak(fraOgMed: LocalDate): ArenaVedtakMedDetaljer =
        vedtakRad(vedtakId = 3, vedtaktype = "S", utfall = "JA", fraOgMed = fraOgMed).medFakta(emptyList())

    private fun unntakaap(verdi: String) = ArenaVedtakfakta("UNNTAKAAP", "Unntak AAP", verdi, idag)
}
