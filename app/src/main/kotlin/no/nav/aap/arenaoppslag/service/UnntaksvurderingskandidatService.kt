package no.nav.aap.arenaoppslag.service

import kotlinx.coroutines.CoroutineDispatcher
import no.nav.aap.arenaoppslag.database.UnntaksvurderingskandidatRepository
import no.nav.aap.arenaoppslag.database.VedtakRepository
import no.nav.aap.arenaoppslag.database.VedtakfaktaRepository
import no.nav.aap.arenaoppslag.database.målDbKall
import no.nav.aap.arenaoppslag.kontrakt.apiv1.Kvotetype
import no.nav.aap.arenaoppslag.modeller.ArenaVedtakMedDetaljer
import no.nav.aap.arenaoppslag.modeller.ArenaVedtakMedMaxdato
import no.nav.aap.arenaoppslag.modeller.ArenaVedtakfakta
import no.nav.aap.arenaoppslag.modeller.Unntaksvurderingskandidat
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.LocalDate

/**
 * Finner personer som snart trenger en vurdering av unntak etter § 11-12:
 * - [Kvotetype.ORDINAER]: ingen unntaksvurdering, og ordinær maksdato er innen 12 uker.
 * - [Kvotetype.UNNTAK]: unntak er innvilget, til-dato er innen 12 uker og før maksdato for unntak.
 */
class UnntaksvurderingskandidatService(
    private val unntaksvurderingskandidatRepository: UnntaksvurderingskandidatRepository,
    private val vedtakRepository: VedtakRepository,
    private val vedtakfaktaRepository: VedtakfaktaRepository,
    private val dbDispatcher: CoroutineDispatcher,
    private val clock: Clock,
) {
    private val logger = LoggerFactory.getLogger(UnntaksvurderingskandidatService::class.java)

    suspend fun hentKandidater(): List<Unntaksvurderingskandidat> = dbDispatcher.målDbKall("unntaksvurderingskandidater") {
        val idag = LocalDate.now(clock)
        val vindu = idag..idag.plusWeeks(UKER_FØR_FRIST)

        val løpendeVedtak = unntaksvurderingskandidatRepository.hentLøpendeVedtakMedFristIPerioden(vindu.start, vindu.endInclusive)
        if (løpendeVedtak.isEmpty()) return@målDbKall emptyList()

        val vedtakPerSak = vedtakRepository.hentVedtakForSaker(løpendeVedtak.map { it.sakId() })
            .mapValues { (_, rader) -> rader.map { it.medFakta(emptyList()) } }

        // Henter bare fakta for vedtakene klassifiseringen trenger, ikke for alle vedtak i sakene
        val vedtakIderMedRelevanteFakta = løpendeVedtak.flatMap { løpende ->
            listOf(løpende.vedtakId) + vedtakPerSak[løpende.sakId()].orEmpty()
                .filter { it.er11_12VedtakEtter(løpende.tilDato) }
                .map { it.vedtakId }
        }
        val faktaPerVedtak = vedtakfaktaRepository.hentForVedtakIder(vedtakIderMedRelevanteFakta)

        løpendeVedtak.mapNotNull { løpende ->
            val vedtakISaken = vedtakPerSak[løpende.sakId()].orEmpty().map { vedtak ->
                vedtak.copy(fakta = faktaPerVedtak[vedtak.vedtakId].orEmpty())
            }
            klassifiser(løpende, faktaPerVedtak[løpende.vedtakId].orEmpty(), vedtakISaken, vindu)
        }.sortedWith(compareBy({ it.utløsendeDato }, { it.saksnummer.toString() }))
    }

    internal fun klassifiser(
        løpende: ArenaVedtakMedMaxdato,
        faktaPåLøpende: List<ArenaVedtakfakta>,
        vedtakISaken: List<ArenaVedtakMedDetaljer>,
        vindu: ClosedRange<LocalDate>,
    ): Unntaksvurderingskandidat? {
        val gyldigeVedtak = vedtakISaken.filterNot { it.erUgyldiggjort() }
        val erAktuell = løpende.aktivitetsfaseKode in ArenaVedtakMedDetaljer.AKTIVITETSFASER_11_12
                && harTilDato(løpende)
                && !erStansetILøpendePeriode(løpende, gyldigeVedtak)
                // Neste periode er allerede vurdert, uansett utfall
                && !harVurderingForNestePeriode(løpende, gyldigeVedtak)
        if (!erAktuell) return null

        val kvotetype = when (faktaPåLøpende.firstOrNull { it.kode == UNNTAKAAP }?.somBooleanVerdi()) {
            null -> Kvotetype.ORDINAER.takeIf { løpende.maxdatoOrdinaer?.let { it in vindu } == true }
            true -> Kvotetype.UNNTAK.takeIf { kanForlengesTilMaksdatoUnntakOgTilDatoIVinduet(løpende, vindu) }
            false -> null
        }

        return kvotetype?.let { lagKandidat(løpende, it) }
    }

    private fun harTilDato(løpende: ArenaVedtakMedMaxdato): Boolean {
        if (løpende.tilDato == null) {
            logger.warn(
                "Mulig datafeil i Arena: løpende vedtak uten til-dato. SakId={}, vedtakId={}",
                løpende.sakId, løpende.vedtakId
            )
        }
        return løpende.tilDato != null
    }

    private fun kanForlengesTilMaksdatoUnntakOgTilDatoIVinduet(
        løpende: ArenaVedtakMedMaxdato,
        vindu: ClosedRange<LocalDate>,
    ): Boolean {
        val maxdatoUnntak = løpende.maxdatoUnntak
        if (maxdatoUnntak == null) {
            logger.warn(
                "Mulig datafeil i Arena: innvilget unntak uten maksdato for unntak. SakId={}, vedtakId={}",
                løpende.sakId, løpende.vedtakId
            )
            return false
        }
        val tilDato = løpende.tilDato
        // Går vedtaket allerede til maksdato for unntak, er det ingenting å forlenge med en ny vurdering
        return tilDato != null && tilDato.isBefore(maxdatoUnntak) && tilDato in vindu
    }

    private fun lagKandidat(løpende: ArenaVedtakMedMaxdato, kvotetype: Kvotetype): Unntaksvurderingskandidat? {
        val kandidat = Unntaksvurderingskandidat.fra(løpende, kvotetype)
        if (kandidat == null) {
            logger.warn(
                "Mulig datafeil i Arena: kandidat for unntaksvurdering mangler fra-dato, til-dato eller " +
                        "ordinær maksdato. SakId={}, vedtakId={}",
                løpende.sakId, løpende.vedtakId
            )
        }
        return kandidat
    }

    private fun erStansetILøpendePeriode(
        løpende: ArenaVedtakMedMaxdato,
        vedtakISaken: List<ArenaVedtakMedDetaljer>,
    ): Boolean {
        val fraOgMed = løpende.fraOgMed ?: return false
        return vedtakISaken.any { vedtak ->
            vedtak.vedtaktypeKode == "S"
                    && vedtak.utfallkode == "JA"
                    && vedtak.rettighetkode == "AAP"
                    && vedtak.statusKode in listOf("IVERK", "AVSLU")
                    && vedtak.fraOgMed != null
                    && !vedtak.fraOgMed.isBefore(fraOgMed)
                    && (løpende.tilDato == null || !vedtak.fraOgMed.isAfter(løpende.tilDato))
        }
    }

    private fun harVurderingForNestePeriode(
        løpende: ArenaVedtakMedMaxdato,
        vedtakISaken: List<ArenaVedtakMedDetaljer>,
    ): Boolean = vedtakISaken
        .filter { it.er11_12VedtakEtter(løpende.tilDato) }
        .any { vedtak -> vedtak.fakta.firstOrNull { it.kode == UNNTAKAAP }?.somBooleanVerdi() != null }

    private fun ArenaVedtakMedDetaljer.er11_12VedtakEtter(dato: LocalDate?): Boolean =
        dato != null && (erEget11_12VedtakEtter(dato) || erStansvedtakMed11_12Etter(dato))

    companion object {
        private const val UKER_FØR_FRIST = 12L
        private const val UNNTAKAAP = "UNNTAKAAP"
    }
}
