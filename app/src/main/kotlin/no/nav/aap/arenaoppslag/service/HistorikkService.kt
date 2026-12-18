package no.nav.aap.arenaoppslag.service

import com.github.benmanes.caffeine.cache.Caffeine
import io.micrometer.core.instrument.binder.cache.CaffeineCacheMetrics
import no.nav.aap.arenaoppslag.Metrics.prometheus
import no.nav.aap.arenaoppslag.Metrics.registrerAntallSignifikanteVedtak
import no.nav.aap.arenaoppslag.Metrics.registrerEnsligSignifikantVedtak
import no.nav.aap.arenaoppslag.Metrics.registrerNyesteSignifikanteVedtak
import no.nav.aap.arenaoppslag.Metrics.registrerSignifikantVedtak
import no.nav.aap.arenaoppslag.SakOgVedtakService
import no.nav.aap.arenaoppslag.database.HistorikkRepository
import no.nav.aap.arenaoppslag.kontrakt.apiv1.HistorikkStatusDetaljResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SakOgVedtakInfoResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SignifikantHistorikkResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SisteSakDetaljer
import no.nav.aap.arenaoppslag.kontrakt.apiv1.TelleverkForPerson
import no.nav.aap.arenaoppslag.modeller.ArenaPersonId
import no.nav.aap.arenaoppslag.modeller.ArenaVedtakMedDetaljer
import no.nav.aap.arenaoppslag.modeller.ArenaVedtakMedMaxdato
import org.slf4j.LoggerFactory
import java.time.LocalDate
import no.nav.aap.arenaoppslag.modeller.ArenaVedtak as ArenaVedtakModell

class HistorikkService(
    private val historikkRepository: HistorikkRepository,
    private val vedtakService: VedtakService,
    private val utbetalingService: PosteringService,
    private val telleverkService: TelleverkService,
    private val sakOgVedtakService: SakOgVedtakService,
    private val vedtakfaktaService: VedtakfaktaService,
) {
    private val logger = LoggerFactory.getLogger(HistorikkService::class.java)

    // Lagrer mappingen fødselsnr -> arena-personId. Bare treff i databasen lagres.
    @Suppress("MagicNumber")
    private val personIdCache = Caffeine.newBuilder()
        .maximumSize(30_000)
        .recordStats()
        .build<String, Int>()

    init {
        CaffeineCacheMetrics.monitor(prometheus, personIdCache, "arenaoppslag_person_id")
    }

    fun signifikantHistorikk(
        personId: ArenaPersonId,
        virkningstidspunkt: LocalDate
    ): SignifikantHistorikkResponse {
        val signifikanteVedtak: List<ArenaVedtakModell> = historikkRepository.hentAlleSignifikanteVedtakForPerson(
            personId,
            virkningstidspunkt
        )
        rapporterMetrikker(signifikanteVedtak)

        val harSignifikantHistorikk = signifikanteVedtak.isNotEmpty()

        return SignifikantHistorikkResponse(harSignifikantHistorikk, signifikanteVedtak.map {
            it.tilKontrakt()
        })
    }

    private fun rapporterMetrikker(vedtakene: List<ArenaVedtakModell>) {
        if (vedtakene.isEmpty()) return

        vedtakene.forEach {
            prometheus.registrerSignifikantVedtak(it)
        }

        prometheus.registrerNyesteSignifikanteVedtak(vedtakene.first())

        prometheus.registrerAntallSignifikanteVedtak(vedtakene.size)

        if (vedtakene.size == 1) {
            prometheus.registrerEnsligSignifikantVedtak(vedtakene.first())
        }
    }

    fun hentHistorikkStatusDetalj(personId: ArenaPersonId): HistorikkStatusDetaljResponse {
        val sisteSakDetaljer = utledSisteSakOgVedtak(personId)

        val kvote = telleverkService.hentTelleverkForPerson(personId)?.let {
            TelleverkForPerson(
                // Korriger feilregistreringer i Arena-teller
                ordineerAAPKvote = if (it.ordineerAAPKvote < 0) 0 else it.ordineerAAPKvote,
                utvidetAAPKvote = if (it.utvidetAAPKvote != null && it.utvidetAAPKvote < 0) 0 else it.utvidetAAPKvote
            )
        }

        val sistePosteringsDato = utbetalingService.hentSisteAapUtbetalingForPerson(personId)

        return HistorikkStatusDetaljResponse(
            kvote,
            sisteSakDetaljer,
            sistePosteringsDato,
        )
    }

    fun hentSakOgVedtakInfo(personId: ArenaPersonId, dato: LocalDate): SakOgVedtakInfoResponse {
        val sisteSakDetaljer = utledSisteSakOgVedtak(personId)
        val sisteKvotebrukendeVedtak = vedtakService.hentSisteKvotebrukendeAapVedtak(personId, dato)

        val harVedtakUnderBehandling = vedtakService.harVedtakUnderBehandling(personId, dato)
        val telleverk = telleverkService.hentTelleverkForPerson(personId)?.let {
            TelleverkForPerson(
                ordineerAAPKvote = if (it.ordineerAAPKvote < 0) 0 else it.ordineerAAPKvote,
                utvidetAAPKvote = if (it.utvidetAAPKvote != null && it.utvidetAAPKvote < 0) 0 else it.utvidetAAPKvote
            )
        }
        return SakOgVedtakInfoResponse(
            sisteSakOgVedtak = sisteSakDetaljer,
            harVedtakUnderBehandling = harVedtakUnderBehandling,
            sisteKvotebrukendeVedtak = sisteKvotebrukendeVedtak?.toKontrakt(),
            telleverk = telleverk
        )
    }

    private fun utledSisteSakOgVedtak(personId: ArenaPersonId): SisteSakDetaljer? {
        val sisteVedtakMedMaksdato = vedtakService.hentSisteLøpendeVedtakDetalj(personId)
        val sisteSakMedVedtak = sisteVedtakMedMaksdato?.saksnummer()
            ?.let { sakOgVedtakService.hentSakMedVedtak(it) }
            ?.let { sak ->
                sak.copy(
                    vedtak = sak.vedtak.filter { vedtaket ->
                        !vedtaket.erUgyldiggjort()
                    }
                )
            }

        return if (sisteVedtakMedMaksdato != null && sisteSakMedVedtak != null) {
            val (unntaksvilkaarInnvilget, unntaksvilkaarGjelderFra) = hent11_12StatusForSaken(
                sisteVedtakMedMaksdato,
                sisteSakMedVedtak.vedtak,
                sisteVedtakMedMaksdato.sakId // samme sakId på alle vedtakene
            )

            sisteSakMedVedtak.tilSisteSakDetaljer(
                sisteVedtak = sisteVedtakMedMaksdato,
                unntaksvilkaarInnvilget = unntaksvilkaarInnvilget,
                unntaksvilkaarGjelderFra = unntaksvilkaarGjelderFra,
            )
        } else null
    }

    private fun hent11_12StatusForSaken(
        sisteLøpendeVedtak: ArenaVedtakMedMaxdato?,
        vedtakeneISisteSak: List<ArenaVedtakMedDetaljer>?,
        sakId: Int?
    ): Pair<Boolean?, LocalDate?> {
        if (vedtakeneISisteSak.isNullOrEmpty()) {
            logger.info("Fant ingen vedtak for sakId=$sakId, kan ikke hente 11-12 status")
            return Pair(null, null)
        }
        // Hvor dataene ligger avhenger av om 11-12 vurderingen er gjort etter gammel eller ny prosedyre.

        // Er 11-12 vurderingen registrert etter ny prosedyre?
        val eget11_12vedtak = vedtakeneISisteSak.filter {
            it.fraOgMed != null
                    && it.fraOgMed.isAfter(sisteLøpendeVedtak?.tilDato)
                    && it.vedtaktypeKode == "O"
                    && it.utfallkode == "NEI"
                    && it.rettighetkode == "AAP"
                    && it.aktivitetsfaseKode in listOf("AU", "UA")
                    && it.statusKode in listOf("IVERK", "AVSLU")
        }
        val faktaPåEget11_12Vedtak = hentUnntakFraVedtakfakta(eget11_12vedtak, sakId)

        // Er 11-12 vurderingen registrert på et Stans-vedtak?
        val stansvedtakMed11_12 = vedtakeneISisteSak.filter {
            it.fraOgMed != null
                    && it.fraOgMed.isAfter(sisteLøpendeVedtak?.tilDato)
                    && it.vedtaktypeKode == "S"
                    && it.utfallkode == "JA"
                    && it.rettighetkode == "AAP"
                    && it.aktivitetsfaseKode in listOf("AU", "UA")
                    && it.statusKode in listOf("IVERK", "AVSLU")
        }
        val faktaPåStanset11_12Vedtak = hentUnntakFraVedtakfakta(stansvedtakMed11_12, sakId)

        // Er 11-12 vurderingen registrert etter gammel prosedyre?
        val faktaPåLøpendeVedtak = sisteLøpendeVedtak?.unntaksvilkaarInnvilget?.let {
            Pair(
                sisteLøpendeVedtak.unntaksvilkaarInnvilget,
                sisteLøpendeVedtak.unntaksvilkaarGjelderFra
            )
        }

        val resultat = when {
            faktaPåLøpendeVedtak != null -> faktaPåLøpendeVedtak
            faktaPåEget11_12Vedtak != null -> faktaPåEget11_12Vedtak
            faktaPåStanset11_12Vedtak != null -> faktaPåStanset11_12Vedtak
            else -> Pair(null, null) // ingen vurdering registrert
        }

        return resultat
    }

    /*
    Hent ut 11-12 status fra vedtakfakta for de aktuelle vedtakene.
    Når 11-12 vilkårene er vurdert, skrives UNNTAKAAP til vedtakfakta,
    J hvis unntak er innvilget, N hvis det ikke er innvilget.
    AAPVILKUNN inneholder datoen unntaksperioden starter fra.

    Det er inkonsistenser i Arena-databasen.
    For de siste to årene (05.11.26):
    Antall vedtak UNNTAKAAP=True og manglende AAPVILKUNN: 5 (0.01%)
    Antall vedtak UNNTAKAAP=False og AAPVILKUNN satt: 11 300 (94.71%)
    Prosenten gjelder for vedtak med samme verdi satt for UNNTAKAAP, og bare iverksatte/avsluttede vedtak.
     */
    private fun hentUnntakFraVedtakfakta(
        aktulleVedtak: List<ArenaVedtakMedDetaljer>,
        sakId: Int?
    ): Pair<Boolean, LocalDate?>? {
        val vedtakene = aktulleVedtak.sortedByDescending { it.fraOgMed }.map { it.vedtakId }
        val faktaPerVedtak = vedtakfaktaService.hentForVedtakliste(vedtakene)
        val faktaene = vedtakene.mapNotNull { vedtakId -> /* må ha en ikke-null mappet verdi for å være relevant */
            val fakta = faktaPerVedtak[vedtakId].orEmpty()
            val unntakVilkårsvurderingUtfall = fakta.firstOrNull { it.kode == "UNNTAKAAP" }?.somBooleanVerdi()
            val unntaksdato = fakta.firstOrNull { it.kode == "AAPVILKUNN" }?.somDatoVerdi()
            // hvis unntak ikke er innvilget, ignorer datoen
            val korrigertUnntaksdato = if (unntakVilkårsvurderingUtfall == false) null else unntaksdato

            if (unntakVilkårsvurderingUtfall == true && korrigertUnntaksdato == null) {
                logger.warn(
                    "Mulig datafeil i Arena: fant vedtak med innvilget unntaksvilkår, " +
                            "men ingen dato for når det gjelder fra. SakId=$sakId, vedtakId=$vedtakId"
                )
            }

            if (unntakVilkårsvurderingUtfall != null) {
                Pair(unntakVilkårsvurderingUtfall, korrigertUnntaksdato)
            } else {
                // vilkårene er ikke vurdert
                null
            }
        }

        if (vedtakene.isNotEmpty() && faktaene.isEmpty()) {
            logger.warn(
                "Fant relevante vedtak for 11-12 for sak {} , men ingen vedtakfakta. Dette kan være en feil i Arena.",
                sakId
            )
        }

        if (faktaene.size > 1) {
            logger.warn("Fant flere aktuelle vedtak med vedtakfakta for 11-12 for sak {}. Bruker den første.", sakId)
        }

        return faktaene.firstOrNull() // de er sortert etter fraOgMed, så første er den nyeste
    }

}
