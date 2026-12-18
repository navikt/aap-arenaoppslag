package no.nav.aap.arenaoppslag

import com.zaxxer.hikari.HikariDataSource
import io.ktor.http.*
import io.ktor.serialization.jackson.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.engine.*
import io.ktor.server.metrics.micrometer.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.callid.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.request.*
import io.ktor.server.routing.*
import io.ktor.utils.io.*
import io.micrometer.core.instrument.binder.logging.LogbackMetrics
import no.nav.aap.arenaoppslag.Metrics.prometheus
import no.nav.aap.arenaoppslag.database.*
import no.nav.aap.arenaoppslag.modeller.ArenaPersonId
import no.nav.aap.arenaoppslag.pdl.IPdlGateway
import no.nav.aap.arenaoppslag.pdl.PdlGateway
import no.nav.aap.arenaoppslag.plugins.MdcKeys
import no.nav.aap.arenaoppslag.plugins.bruker
import no.nav.aap.arenaoppslag.plugins.statusPages
import no.nav.aap.arenaoppslag.service.HistorikkService
import no.nav.aap.arenaoppslag.service.InternService
import no.nav.aap.arenaoppslag.service.ManuellFordelingsgrunnlagService
import no.nav.aap.arenaoppslag.service.MeldekortService
import no.nav.aap.arenaoppslag.service.MigreringService
import no.nav.aap.arenaoppslag.service.OppgaveService
import no.nav.aap.arenaoppslag.service.PersonService
import no.nav.aap.arenaoppslag.service.PosteringService
import no.nav.aap.arenaoppslag.service.SakService
import no.nav.aap.arenaoppslag.service.SaksopplysningService
import no.nav.aap.arenaoppslag.service.TelleverkService
import no.nav.aap.arenaoppslag.service.TilkjentYtelserService
import no.nav.aap.arenaoppslag.service.UnntaksvurderingskandidatService
import no.nav.aap.arenaoppslag.service.VedtakService
import no.nav.aap.arenaoppslag.service.VedtakfaktaService
import no.nav.aap.arenaoppslag.tilgang.TilgangGateway
import no.nav.aap.arenaoppslag.tilgang.TilgangGatewayImpl
import no.nav.aap.arenaoppslag.tilgang.TilgangkontrollService
import no.nav.aap.komponenter.server.auth.IdentityProvider
import no.nav.aap.komponenter.server.authentication
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.*
import javax.sql.DataSource

val logger = LoggerFactory.getLogger("App")

@Suppress("MagicNumber")
fun main() {
    Thread.currentThread().setUncaughtExceptionHandler { _, e -> logger.error("Uhåndtert feil", e) }
    embeddedServer(Netty, configure = {
        // Vi følger ktor sin metodikk for å regne ut tuning parametre som funksjon av parallellitet
        // https://github.com/ktorio/ktor/blob/3.3.2/ktor-server/ktor-server-core/common/src/io/ktor/server/engine/ApplicationEngine.kt#L30
        connectionGroupSize = AppConfig.ktorParallellitet / 2 + 1
        workerGroupSize = AppConfig.ktorParallellitet / 2 + 1
        callGroupSize = AppConfig.ktorParallellitet

        shutdownGracePeriod = AppConfig.shutdownGracePeriod.inWholeMilliseconds
        shutdownTimeout = AppConfig.shutdownTimeout.inWholeMilliseconds

        connector {
            port = 8080
        }
    }, module = Application::server).start(wait = true)
}

fun Application.server(
    config: AppConfig = AppConfig(),
    datasource: DataSource = ArenaDatasource.create(config.database),
    pdlGateway: IPdlGateway = PdlGateway(),
    tilgangGateway: TilgangGatewayImpl = TilgangGatewayImpl(),
) {
    statusPages()

    install(MicrometerMetrics) {
        registry = prometheus
        meterBinders += LogbackMetrics()
    }
    install(ContentNegotiation) {
        register(
            ContentType.Application.Json,
            JacksonConverter(objectMapper = DefaultJsonMapper.objectMapper(), true)
        )
    }
    install(CallLogging) {
        callIdMdc(MdcKeys.CallId)
        // For å unngå rare tegn i loggene
        disableDefaultColors()
        filter { call -> call.request.path().startsWith("/actuator").not() }
        mdc(MdcKeys.User) { call -> runCatching { call.bruker().ident }.getOrNull() }
    }
    install(CallId) {
        retrieveFromHeader(HttpHeaders.XCorrelationId)
        generate { UUID.randomUUID().toString() }
    }

    authentication(listOf(IdentityProvider.ENTRA_ID))

    routes(datasource, pdlGateway)

    warmup(datasource)

    monitor.subscribe(ApplicationStarted) { environment ->
        environment.log.info("ktor har startet opp.")
    }
    monitor.subscribe(ApplicationStopPreparing) { environment ->
        environment.log.info("ktor forbereder seg på å stoppe.")
    }
    monitor.subscribe(ApplicationStopping) { environment ->
        environment.log.info(
            "ktor stopper nå å ta imot nye requester, " +
                    "og lar mottatte requester kjøre frem til timeout."
        )
    }
    monitor.subscribe(ApplicationStopped) { environment ->
        environment.log.info(
            "ktor har fullført nedstoppingen sin. " +
                    "Eventuelle requester og annet arbeid som ikke ble fullført innen timeout ble avbrutt."
        )
        try {
            val hikariDS = datasource as HikariDataSource
            // Don't close H2 databases - they need to stay alive for test reuse
            val isTestApp = hikariDS.jdbcUrl.contains("jdbc:h2:", ignoreCase = true)
            if (!isTestApp) {
                hikariDS.close()
            }
        } catch (_: Exception) {
            // Ignorert
        }
    }
}

private fun warmup(datasource: DataSource) {
    val historikkService = skapHistorikkService(datasource)
    val sakService = skapSakListeService(datasource)
    val fiktivArenaPerson = ArenaPersonId(0xcafebabe.toInt())

    try {
        // Dette gjøres for å unngå at etter redeploy tar første query 2-3 sekund
        historikkService.signifikantHistorikk(fiktivArenaPerson, LocalDate.now())

        // Generell innlasting av objektgraf og cache-opprettelse
        sakService.hentSakerForPerson(fiktivArenaPerson)
    } catch (e: CancellationException) {
        logger.warn("Warmup avbrutt fordi applikasjonen stopper.")
        throw e
    }
}

// Bruker ikke RepositoryRegistry fra Kelvin-komponenter fordi vi er på Oracle DB her,
// med annet opplegg for parameterized queries
private fun skapInternService(datasource: DataSource): InternService {
    val periodeRepository = PeriodeRepository(datasource)
    val maksimumRepository = MaksimumRepository(datasource)
    val vedtakRepository = VedtakRepository(datasource)

    return InternService(maksimumRepository, periodeRepository, vedtakRepository, datasource.tilDbDispatcher())
}

private fun skapHistorikkService(datasource: DataSource): HistorikkService {
    val historikkRepository = HistorikkRepository(datasource)
    return HistorikkService(
        historikkRepository,
        skapVedtakService(datasource),
        skapUtbetalingService(datasource),
        skapTelleverkService(datasource),
        skapSakOgVedtakService(datasource),
        skapVedtakfaktaService(datasource)
    )
}

private fun skapVedtakService(datasource: DataSource): VedtakService {
    return VedtakService(VedtakRepository(datasource), VedtakfaktaRepository(datasource))
}

private fun skapSakOgVedtakService(datasource: DataSource): SakOgVedtakService {
    val vedtakRepository = VedtakRepository(datasource)
    val sakRepository = SakRepository(datasource)
    val vedtakfaktaRepository = VedtakfaktaRepository(datasource)
    val vilkårsvurderingRepository = VilkårsvurderingRepository(datasource)
    return SakOgVedtakService(sakRepository, vedtakRepository, vedtakfaktaRepository, vilkårsvurderingRepository)
}

private fun skapVedtakfaktaService(datasource: DataSource): VedtakfaktaService {
    val vedtakfaktaRepository = VedtakfaktaRepository(datasource)
    return VedtakfaktaService(vedtakfaktaRepository)
}

private fun skapSakListeService(datasource: DataSource): SakService {
    val sakRepository = SakRepository(datasource)
    val vedtakfaktaRepository = VedtakfaktaRepository(datasource)
    return SakService(sakRepository, vedtakfaktaRepository)
}

private fun skapTelleverkService(datasource: DataSource): TelleverkService {
    val telleverkRepository = TelleverkRepository(datasource)
    return TelleverkService(telleverkRepository)
}

private fun skapUtbetalingService(datasource: DataSource): PosteringService {
    val posteringRepository = PosteringRepository(datasource)
    return PosteringService(posteringRepository)
}

private fun skapTilkjentYtelserService(
    datasource: DataSource,
    telleverkService: TelleverkService,
): TilkjentYtelserService {
    val meldekortRepository = MeldekortRepository(datasource)
    return TilkjentYtelserService(meldekortRepository, telleverkService)
}

private fun skapMigreringService(datasource: DataSource, telleverkService: TelleverkService): MigreringService {
    val vedtakRepository = VedtakRepository(datasource)
    val meldekortperiodeRepository = MeldekortperiodeRepository(datasource)
    val vilkårsvurderingRepository = VilkårsvurderingRepository(datasource)
    val medisinskOpplysningRepository = MedisinskOpplysningRepository(datasource)
    val vedtakfaktaRepository = VedtakfaktaRepository(datasource)
    return MigreringService(
        vedtakRepository,
        meldekortperiodeRepository,
        telleverkService,
        vilkårsvurderingRepository,
        medisinskOpplysningRepository,
        vedtakfaktaRepository
    )
}

private fun skapManuellFordelingsgrunnlagService(
    datasource: DataSource,
    telleverkService: TelleverkService,
): ManuellFordelingsgrunnlagService {
    return ManuellFordelingsgrunnlagService(
        skapSakListeService(datasource),
        skapUtbetalingService(datasource),
        telleverkService,
        skapOppgaveService(datasource),
    )
}

private fun skapPersonService(datasource: DataSource, pdlGateway: IPdlGateway): PersonService {
    val personRepository = PersonRepository(datasource)
    val sakRepository = SakRepository(datasource)
    return PersonService(personRepository, sakRepository, pdlGateway)
}

private fun skapSaksopplysningService(datasource: DataSource): SaksopplysningService {
    val saksopplysningRepository = SaksopplysningRepository(datasource)
    return SaksopplysningService(saksopplysningRepository)
}

private fun skapOppgaveService(datasource: DataSource): OppgaveService {
    val oppgaveRepository = OppgaveRepository(datasource)
    return OppgaveService(oppgaveRepository)
}

private fun skapMeldekortService(datasource: DataSource): MeldekortService {
    val meldekortRepository = MeldekortRepository(datasource)
    return MeldekortService(meldekortRepository)
}

private fun skapUnntaksvurderingskandidatService(datasource: DataSource): UnntaksvurderingskandidatService =
    UnntaksvurderingskandidatService(
        UnntaksvurderingskandidatRepository(datasource),
        VedtakRepository(datasource),
        VedtakfaktaRepository(datasource),
        datasource.tilDbDispatcher(),
        Clock.system(ZoneId.of("Europe/Oslo")),
    )

private fun skapTilgangkontrollService(datasource: DataSource, pdlGateway: IPdlGateway, tilgangGateway: TilgangGateway): TilgangkontrollService {
    val tilgangkontrollService = TilgangkontrollService(
        tilgangGateway = tilgangGateway,
        personService = skapPersonService(datasource, pdlGateway)
    )
    return tilgangkontrollService
}

private fun Application.routes(
    datasource: DataSource,
    pdlGateway: IPdlGateway,
) {
    val internService = skapInternService(datasource)
    val sakOgVedtakService = skapSakOgVedtakService(datasource)
    val telleverkService = skapTelleverkService(datasource)
    val personService = skapPersonService(datasource, pdlGateway)
    val historikkService = skapHistorikkService(datasource)
    val vedtakService = skapVedtakService(datasource)
    val sakListeService = skapSakListeService(datasource)
    val utbetalingService = skapUtbetalingService(datasource)
    val saksopplysningService = skapSaksopplysningService(datasource)
    val tilkjentYtelserService = skapTilkjentYtelserService(datasource, telleverkService)
    val oppgaveService = skapOppgaveService(datasource)
    val manuellFordelingsgrunnlagService = skapManuellFordelingsgrunnlagService(datasource, telleverkService)
    val migreringService = skapMigreringService(datasource, telleverkService)
    val meldekortService = skapMeldekortService(datasource)
    val unntaksvurderingskandidatService = skapUnntaksvurderingskandidatService(datasource)
    val tilgangGateway = TilgangGatewayImpl()
    val tilgangskontrollService = skapTilgangkontrollService(datasource, pdlGateway, tilgangGateway)

    routing {
        actuator(prometheus)

        authenticate(IdentityProvider.ENTRA_ID.value) {
            route("/intern") {
                // Eksterne APIer i hovedsak brukt av aap-api-intern
                // Gammelt endepunkt, ikke legg til nye routes her!
                perioder(internService)
                maksimum(internService)
                saker(internService)

                // Nye routes
                manuellFordelingsgrunnlag(manuellFordelingsgrunnlagService, personService)
            }
            route("/api/v1") {
                // Eksterne APIer som kan brukes av andre. Brekkende endringer vil enten varsles eller versjoneres.
                historikk(historikkService, personService)
                telleverk(telleverkService, personService)
                sakerForPerson(sakListeService, personService)
                maksdato(sakListeService, personService)
                samordning(vedtakService, personService, meldekortService)
                utbetalinger(utbetalingService, personService)
                vedtakForPerson(sakOgVedtakService, personService)
                lopendeVedtak(vedtakService, personService)
                sak(sakOgVedtakService)
                unntaksvurderingskandidater(unntaksvurderingskandidatService)
            }
            route("/api/intern") {
                // Visningsklienten bruker disse endepunktene, og de er ikke ment for andre.
                // Kontrakten på disse endepunktene kan endre seg helt uten forvarsel
                sakDetaljert(
                    sakOgVedtakService = sakOgVedtakService,
                    saksopplysningService = saksopplysningService,
                )
                tilkjentYtelseForSak(
                    sakService = sakListeService,
                    tilkjentYtelserService = tilkjentYtelserService
                )
                oppgaverForSak(
                    sakService = sakListeService,
                    oppgaveService = oppgaveService
                )
                kvotehistorikkForSak(
                    sakService = sakListeService,
                    telleverkService = telleverkService,
                    tilgangskontrollService = tilgangskontrollService
                )
                telleverkForSak(
                    sakService = sakListeService,
                    posteringService = utbetalingService,
                    telleverkService = telleverkService,
                )

            }
            route("/api/migrering") {
                migrering(
                    sakService = sakListeService,
                    migreringService = migreringService,
                )
            }
        }
    }
}
