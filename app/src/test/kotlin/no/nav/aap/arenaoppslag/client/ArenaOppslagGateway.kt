package no.nav.aap.arenaoppslag.client

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import io.ktor.client.HttpClient
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.accept
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.server.testing.testApplication
import no.nav.aap.arenaoppslag.TestConfig
import no.nav.aap.arenaoppslag.TestConfig.jsonHttpClient
import no.nav.aap.arenaoppslag.kontrakt.apiv1.ArenaSakMedVedtakResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.ArenaVedtak
import no.nav.aap.arenaoppslag.kontrakt.apiv1.ArenaVedtakMedDetaljer
import no.nav.aap.arenaoppslag.kontrakt.apiv1.HarHistorikkRequest
import no.nav.aap.arenaoppslag.kontrakt.apiv1.HarHistorikkResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.HistorikkStatusDetaljResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.LopendeVedtakResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.MaksdatoMedVedtakResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.MaksdatoRequest
import no.nav.aap.arenaoppslag.kontrakt.apiv1.MaksdatoSamordningRequest
import no.nav.aap.arenaoppslag.kontrakt.apiv1.MaksdatoSamordningResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SakOgVedtakInfoRequest
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SakOgVedtakInfoResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SignifikantHistorikkRequest
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SignifikantHistorikkResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SisteUtbetalingerRequest
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SisteUtbetalingerResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.UnntaksvurderingskandidaterResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.VedtakForPersonRequest
import no.nav.aap.arenaoppslag.kontrakt.intern.InternVedtakRequest
import no.nav.aap.arenaoppslag.kontrakt.intern.ManuellFordelingsgrunnlagRequest
import no.nav.aap.arenaoppslag.kontrakt.intern.ManuellFordelingsgrunnlagResponse
import no.nav.aap.arenaoppslag.kontrakt.intern.PerioderMed11_17Response
import no.nav.aap.arenaoppslag.kontrakt.intern.PerioderResponse
import no.nav.aap.arenaoppslag.kontrakt.intern.SakStatus
import no.nav.aap.arenaoppslag.kontrakt.intern.SakerRequest
import no.nav.aap.arenaoppslag.kontrakt.migrering.ArenaBeregningstidspunktResponse
import no.nav.aap.arenaoppslag.kontrakt.migrering.ArenaForutgaaendeMedlemskapResponse
import no.nav.aap.arenaoppslag.kontrakt.migrering.ArenaOppholdskravResponse
import no.nav.aap.arenaoppslag.kontrakt.migrering.ArenaRefusjonskravResponse
import no.nav.aap.arenaoppslag.kontrakt.migrering.ArenaSykdomsvurderingResponse
import no.nav.aap.arenaoppslag.kontrakt.migrering.ArenaVedtaksperiodeResponse
import no.nav.aap.arenaoppslag.kontrakt.modeller.Maksimum
import no.nav.aap.arenaoppslag.modeller.ArenaOppgave
import no.nav.aap.arenaoppslag.modeller.ArenaSakDetaljert
import no.nav.aap.arenaoppslag.modeller.KvotebrukHendelse
import no.nav.aap.arenaoppslag.modeller.MeldekortStartukeRequest
import no.nav.aap.arenaoppslag.modeller.MeldekortStartukeResponse
import no.nav.aap.arenaoppslag.modeller.TelleverkResponse
import no.nav.aap.arenaoppslag.modeller.TilkjentYtelseResponse
import no.nav.aap.arenaoppslag.server
import no.nav.aap.arenaoppslag.util.AzureTokenGen
import no.nav.aap.arenaoppslag.util.FakePdlGateway
import no.nav.aap.arenaoppslag.util.Fakes
import org.slf4j.LoggerFactory
import javax.sql.DataSource

private val log = LoggerFactory.getLogger(ArenaOppslagGateway::class.java)

private val objectMapper =
    jacksonObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).registerModule(JavaTimeModule())


class ArenaOppslagGateway(private val tokenProvider: AzureTokenGen, private val httpClient: HttpClient) {
    suspend fun hentPerioder(
        vedtakRequest: InternVedtakRequest

    ): PerioderResponse = gjørArenaOppslag<PerioderResponse, InternVedtakRequest
            >(
        "/intern/perioder", vedtakRequest
    ).getOrThrow()

    suspend fun hentPerioderInkludert11_17(
        req: InternVedtakRequest,
    ): PerioderMed11_17Response = gjørArenaOppslag<PerioderMed11_17Response, InternVedtakRequest
            >(
        "/intern/perioder/11-17", req
    ).getOrThrow()

    suspend fun hentMaksdatoByPerson(
        req: MaksdatoRequest
    ): MaksdatoMedVedtakResponse =
        gjørArenaOppslag<MaksdatoMedVedtakResponse, MaksdatoRequest>(
            "/api/v1/person/maksdato", req
        ).getOrThrow()

    suspend fun hentMaksdatoSamordningByPerson(
        req: MaksdatoSamordningRequest
    ): MaksdatoSamordningResponse =
        gjørArenaOppslag<MaksdatoSamordningResponse, MaksdatoSamordningRequest>(
            "/api/v1/samordning/person/maksdato", req
        ).getOrThrow()

    suspend fun hentSisteUtbetalingISaker(
        req: SisteUtbetalingerRequest
    ): SisteUtbetalingerResponse =
        gjørArenaOppslag<SisteUtbetalingerResponse, SisteUtbetalingerRequest>(
            "/api/v1/utbetalinger/siste", req
        ).getOrThrow()

    suspend fun hentManuellFordelingsgrunnlag(
        req: ManuellFordelingsgrunnlagRequest
    ): ManuellFordelingsgrunnlagResponse =
        gjørArenaOppslag<ManuellFordelingsgrunnlagResponse, ManuellFordelingsgrunnlagRequest>(
            "/intern/manuell-fordelingsgrunnlag", req
        ).getOrThrow()

    suspend fun hentVedtakForPerson(
        req: VedtakForPersonRequest
    ): List<ArenaVedtak> =
        gjørArenaOppslag<List<ArenaVedtak>, VedtakForPersonRequest>(
            "/api/v1/person/vedtak", req
        ).getOrThrow()

    suspend fun hentVedtakDetaljerForPerson(
        req: VedtakForPersonRequest
    ): List<ArenaVedtakMedDetaljer> =
        gjørArenaOppslag<List<ArenaVedtakMedDetaljer>, VedtakForPersonRequest>(
            "/api/v1/person/vedtak/detaljert", req
        ).getOrThrow()

    suspend fun hentLopendeVedtak(
        req: VedtakForPersonRequest
    ): LopendeVedtakResponse =
        gjørArenaOppslag<LopendeVedtakResponse, VedtakForPersonRequest>(
            "/api/v1/person/vedtak/lopende", req
        ).getOrThrow()

    suspend fun hentSakerByFnr(
        req: SakerRequest
    ): List<SakStatus> =
        gjørArenaOppslag<List<SakStatus>, SakerRequest>(
            "/intern/saker", req
        ).getOrThrow()

    suspend fun hentMaksimum(
        req: InternVedtakRequest

    ): Maksimum = gjørArenaOppslag<Maksimum, InternVedtakRequest>(
        "/intern/maksimum", req
    ).getOrThrow()

    suspend fun harHistorikk(
        req: HarHistorikkRequest
    ): HarHistorikkResponse =
        gjørArenaOppslag<HarHistorikkResponse, HarHistorikkRequest>(
            "/api/v1/person/historikk", req
        ).getOrThrow()

    suspend fun harSignifikantHistorikk(
        req: SignifikantHistorikkRequest
    ): SignifikantHistorikkResponse =
        gjørArenaOppslag<SignifikantHistorikkResponse, SignifikantHistorikkRequest>(
            "/api/v1/person/historikk/signifikant", req
        ).getOrThrow()

    suspend fun hentHistorikkStatusDetalj(
        req: SignifikantHistorikkRequest
    ): HistorikkStatusDetaljResponse =
        gjørArenaOppslag<HistorikkStatusDetaljResponse, SignifikantHistorikkRequest>(
            "/api/v1/person/historikk/status/detalj", req
        ).getOrThrow()

    suspend fun hentSakOgVedtakInfo(
        req: SakOgVedtakInfoRequest
    ): SakOgVedtakInfoResponse =
        gjørArenaOppslag<SakOgVedtakInfoResponse, SakOgVedtakInfoRequest>(
            "/api/v1/person/historikk/status/sak-og-vedtak-info", req
        ).getOrThrow()

    suspend fun hentTilkjentYtelse(sakid: String): TilkjentYtelseResponse =
        gjørArenaOppslagGet<TilkjentYtelseResponse>(
            "/api/intern/sak/$sakid/tilkjent-ytelse"
        ).getOrThrow()

    suspend fun hentTilkjentYtelseStatus(sakid: String): HttpStatusCode =
        hentStatus("/api/intern/sak/$sakid/tilkjent-ytelse")

    suspend fun hentTelleverk(sakid: String): TelleverkResponse =
        gjørArenaOppslagGet<TelleverkResponse>(
            "/api/intern/sak/$sakid/telleverk"
        ).getOrThrow()

    suspend fun hentTelleverkStatus(sakid: String): HttpStatusCode =
        hentStatus("/api/intern/sak/$sakid/telleverk")

    suspend fun hentKvotehistorikk(sakid: String): List<KvotebrukHendelse> =
        gjørArenaOppslagGet<List<KvotebrukHendelse>>(
            "/api/intern/sak/$sakid/kvotehistorikk"
        ).getOrThrow()

    suspend fun hentKvotehistorikkStatus(sakid: String): HttpStatusCode =
        hentStatus("/api/intern/sak/$sakid/kvotehistorikk")

    suspend fun hentOppgaver(sakid: String): List<ArenaOppgave> =
        gjørArenaOppslagGet<List<ArenaOppgave>>(
            "/api/intern/sak/$sakid/oppgaver"
        ).getOrThrow()

    suspend fun hentOppgaverStatus(sakid: String): HttpStatusCode =
        hentStatus("/api/intern/sak/$sakid/oppgaver")

    suspend fun hentSykdomsvurdering(saksnummer: String): ArenaSykdomsvurderingResponse =
        gjørArenaOppslagGet<ArenaSykdomsvurderingResponse>(
            "/api/migrering/$saksnummer/sykdom"
        ).getOrThrow()

    suspend fun hentSykdomsvurderingStatus(saksnummer: String): HttpStatusCode =
        hentStatus("/api/migrering/$saksnummer/sykdom")

    suspend fun hentMeldekortStartuke(
        req: MeldekortStartukeRequest
    ): MeldekortStartukeResponse =
        gjørArenaOppslag<MeldekortStartukeResponse, MeldekortStartukeRequest>(
            "/api/v1/samordning/meldekort/startuke", req
        ).getOrThrow()

    suspend fun hentRefusjonskrav(saksnummer: String): ArenaRefusjonskravResponse =
        gjørArenaOppslagGet<ArenaRefusjonskravResponse>(
            "/api/migrering/$saksnummer/refusjonskrav"
        ).getOrThrow()

    suspend fun hentRefusjonskravStatus(saksnummer: String): HttpStatusCode =
        hentStatus("/api/migrering/$saksnummer/refusjonskrav")

    suspend fun hentBeregningstidspunkt(saksnummer: String): ArenaBeregningstidspunktResponse =
        gjørArenaOppslagGet<ArenaBeregningstidspunktResponse>(
            "/api/migrering/$saksnummer/beregningstidspunkt"
        ).getOrThrow()

    suspend fun hentBeregningstidspunktStatus(saksnummer: String): HttpStatusCode =
        hentStatus("/api/migrering/$saksnummer/beregningstidspunkt")

    suspend fun hentOppholdskrav(saksnummer: String): ArenaOppholdskravResponse =
        gjørArenaOppslagGet<ArenaOppholdskravResponse>(
            "/api/migrering/$saksnummer/oppholdskrav"
        ).getOrThrow()

    suspend fun hentOppholdskravStatus(saksnummer: String): HttpStatusCode =
        hentStatus("/api/migrering/$saksnummer/oppholdskrav")

    suspend fun hentForutgaaendeMedlemskap(saksnummer: String): ArenaForutgaaendeMedlemskapResponse =
        gjørArenaOppslagGet<ArenaForutgaaendeMedlemskapResponse>(
            "/api/migrering/$saksnummer/forutgaaende-medlemskap"
        ).getOrThrow()

    suspend fun hentForutgaaendeMedlemskapStatus(saksnummer: String): HttpStatusCode =
        hentStatus("/api/migrering/$saksnummer/forutgaaende-medlemskap")

    suspend fun hentVedtaksperiode(saksnummer: String): ArenaVedtaksperiodeResponse =
        gjørArenaOppslagGet<ArenaVedtaksperiodeResponse>(
            "/api/migrering/$saksnummer/vedtaksperiode"
        ).getOrThrow()

    suspend fun hentVedtaksperiodeStatus(saksnummer: String): HttpStatusCode =
        hentStatus("/api/migrering/$saksnummer/vedtaksperiode")

    suspend fun hentUnntaksvurderingskandidater(): UnntaksvurderingskandidaterResponse =
        gjørArenaOppslagGet<UnntaksvurderingskandidaterResponse>("/api/v1/unntaksvurderingskandidater").getOrThrow()

    private suspend fun hentStatus(endepunkt: String): HttpStatusCode {
        val token = tokenProvider.generate()
        // Testklienten validerer respons og kaster på feilstatus, så statusen hentes fra unntaket
        return try {
            httpClient.get(endepunkt) {
                accept(ContentType.Application.Json)
                bearerAuth(token)
            }.status
        } catch (e: ResponseException) {
            e.response.status
        }
    }

    private suspend inline fun <reified T> gjørArenaOppslagGet(
        endepunkt: String
    ): Result<T> {
        var fikkToken = false
        var fikkArenaData = false

        return runCatching {
            val token = tokenProvider.generate().also { fikkToken = true }

            val arenaResponse = httpClient.get(endepunkt) {
                accept(ContentType.Application.Json)
                bearerAuth(token)
            }.also {
                if (it.status.isSuccess()) {
                    fikkArenaData = true
                }
            }

            objectMapper.readValue<T>(arenaResponse.bodyAsText())
        }.onFailure { e ->
            when {
                !fikkToken -> log.error("Fetch av token for Arena-oppslag feilet", e)
                !fikkArenaData -> log.error("Fetch av Arena-data feilet for '$endepunkt'", e)
                else -> log.error("Parsefeil for '$endepunkt'", e)
            }
        }
    }

    suspend fun hentSak(sakId: String): ArenaSakMedVedtakResponse {
        val token = tokenProvider.generate()
        val arenaResponse = httpClient.get("/api/v1/sak/$sakId") {
            accept(ContentType.Application.Json)
            bearerAuth(token)
        }
        return objectMapper.readValue(arenaResponse.bodyAsText())
    }

    suspend fun hentSakDetaljert(sakId: String): ArenaSakDetaljert {
        val token = tokenProvider.generate()
        val arenaResponse = httpClient.get("/api/intern/sak/$sakId/detaljert") {
            accept(ContentType.Application.Json)
            bearerAuth(token)
        }
        return objectMapper.readValue(arenaResponse.bodyAsText())
    }

    private suspend inline fun <reified T, reified V> gjørArenaOppslag(
        endepunkt: String, req: V
    ): Result<T> {
        // Vi starter en kjede av kall og prosessering, hvor hvert steg kan feile.
        var fikkToken = false
        var fikkArenaData = false

        val parsedResult = runCatching {
            val token = tokenProvider.generate().also {
                fikkToken = true
            }

            val arenaResponse = httpClient.post(endepunkt) {
                accept(ContentType.Application.Json)
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                // Serialize explicitly to avoid flaky request streaming races in Ktor test host.
                setBody(objectMapper.writeValueAsString(req))
            }.also {
                if (it.status.isSuccess()) {
                    fikkArenaData = true
                }
            }

            objectMapper.readValue<T>(arenaResponse.bodyAsText())
        }.onFailure { e ->
            when {
                !fikkToken -> log.error("Fetch av token for Arena-oppslag feilet", e)
                !fikkArenaData -> log.error("Fetch av Arena-data feilet for '$endepunkt'", e)
                else -> {
                    log.error("Parsefeil for '$endepunkt'", e)
                }
            }
        }
        return parsedResult
    }

    companion object {
        fun withTestServer(
            dataSource: DataSource,
            navIdent: String? = null,
            testBody: suspend (ArenaOppslagGateway) -> Unit,
        ) {
            Fakes().use {
                val config = TestConfig.default()
                val tokenProvider = AzureTokenGen("issuer", "arenaoppslag", navIdent)
                testApplication {
                    application {
                        server(
                            config,
                            dataSource,
                            FakePdlGateway(),
                        )
                    }
                    val gateway = ArenaOppslagGateway(tokenProvider, jsonHttpClient)

                    testBody(gateway)
                }
            }
        }
    }

}
