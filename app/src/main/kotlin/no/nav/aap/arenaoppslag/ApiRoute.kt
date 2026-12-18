package no.nav.aap.arenaoppslag

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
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
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SakerResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SignifikantHistorikkRequest
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SignifikantHistorikkResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SisteUtbetalingerRequest
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SisteUtbetalingerResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.UnntaksvurderingskandidaterResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.VedtakForPersonRequest
import no.nav.aap.arenaoppslag.kontrakt.intern.TellerRequest
import no.nav.aap.arenaoppslag.modeller.MeldekortStartukeRequest
import no.nav.aap.arenaoppslag.modeller.MeldekortStartukeResponse
import no.nav.aap.arenaoppslag.modeller.PersonIdentifikator
import no.nav.aap.arenaoppslag.modeller.Saksnummer
import no.nav.aap.arenaoppslag.service.HistorikkService
import no.nav.aap.arenaoppslag.service.MeldekortService
import no.nav.aap.arenaoppslag.service.PersonService
import no.nav.aap.arenaoppslag.service.PosteringService
import no.nav.aap.arenaoppslag.service.SakService
import no.nav.aap.arenaoppslag.service.TelleverkService
import no.nav.aap.arenaoppslag.service.UnntaksvurderingskandidatService
import no.nav.aap.arenaoppslag.service.VedtakService
import java.time.LocalDate
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SakerRequest as SakerRequestV1

fun Route.historikk(
    historikkService: HistorikkService,
    personService: PersonService,
) {

    post("/person/historikk/signifikant") {
        logger.info("Sjekker om personens AAP-Arena-historikk er signifikant for saksbehandling i Kelvin")
        val request: SignifikantHistorikkRequest = call.receive()
        val personidentifikator = PersonIdentifikator.fromString(request.personidentifikator)
        if (personidentifikator == null) {
            logger.info("Personidentifikator er på et ugyldig format")
            return@post call.respond(HttpStatusCode.BadRequest)
        }
        val personId = personService.hentPersonIdentifikator(personidentifikator)
            ?: return@post call.respond(SignifikantHistorikkResponse.ingen)

        val response: SignifikantHistorikkResponse = historikkService.signifikantHistorikk(
            personId, request.virkningstidspunkt
        )

        call.respond(response)
    }

    post("/person/historikk") {
        logger.info("Sjekker om person har historikk i AAP-Arena")
        val request: HarHistorikkRequest = call.receive()
        val personidentifikator = PersonIdentifikator.fromString(request.personidentifikator)
        if (personidentifikator == null) {
            logger.info("Personidentifikator er på et ugyldig format")
            return@post call.respond(HttpStatusCode.BadRequest)
        }

        val personId = personService.hentPersonIdentifikator(personidentifikator)
        val response = when (personId) {
            null -> HarHistorikkResponse.nei
            else -> HarHistorikkResponse.ja
        }
        call.respond(response)
    }

    post("/person/historikk/status/detalj") {
        logger.info("Henter siste arena-status for person")
        val request: SignifikantHistorikkRequest = call.receive()
        val personidentifikator = PersonIdentifikator.fromString(request.personidentifikator)
        if (personidentifikator == null) {
            logger.info("Personidentifikator er på et ugyldig format")
            return@post call.respond(HttpStatusCode.BadRequest)
        }
        val personId = personService.hentPersonIdentifikator(personidentifikator) ?: return@post call.respond(
            HistorikkStatusDetaljResponse.ingen
        )

        val detaljer = historikkService.hentHistorikkStatusDetalj(personId)

        call.respond(HttpStatusCode.OK, detaljer)
    }

    post("/person/historikk/status/sak-og-vedtak-info") {
        val request: SakOgVedtakInfoRequest = call.receive()
        val personidentifikator = PersonIdentifikator.fromString(request.personidentifikator)
        if (personidentifikator == null) {
            logger.info("Personidentifikator er på et ugyldig format")
            return@post call.respond(HttpStatusCode.BadRequest)
        }
        val personId = personService.hentPersonIdentifikator(personidentifikator) ?: return@post call.respond(
            SakOgVedtakInfoResponse(
                sisteSakOgVedtak = null,
                harVedtakUnderBehandling = false,
                sisteKvotebrukendeVedtak = null,
            )
        )

        val sakOgVedtakInfo = historikkService.hentSakOgVedtakInfo(personId, request.søknadMottattDato)
        call.respond(HttpStatusCode.OK, sakOgVedtakInfo)
    }
}

fun Route.sakerForPerson(sakService: SakService, personService: PersonService) {
    post("/person/saker") {
        logger.info("Henter saker for person")
        val request: SakerRequestV1 = call.receive()

        val personidentifikator = PersonIdentifikator.fromString(request.personidentifikator)
        if (personidentifikator == null) {
            logger.info("Personidentifikator er på et ugyldig format")
            return@post call.respond(HttpStatusCode.BadRequest)
        }
        val personId = personService.hentPersonIdentifikator(personidentifikator)
            ?: return@post call.respond(HttpStatusCode.NotFound, "Fant ikke personen i Arena")

        val respons: SakerResponse = sakService.hentSakerForPerson(personId)

        call.respond(HttpStatusCode.OK, respons)
    }
}

fun Route.maksdato(sakService: SakService, personService: PersonService) {
    post("/person/maksdato") {
        logger.info("Henter maksdato-AAP for person")
        val request: MaksdatoRequest = call.receive()
        val personidentifikator = PersonIdentifikator.fromString(request.personidentifikator)
        if (personidentifikator == null) {
            logger.info("Personidentifikator er på et ugyldig format")
            return@post call.respond(HttpStatusCode.BadRequest)
        }
        val personId = personService.hentPersonIdentifikator(personidentifikator)
            ?: return@post call.respond(HttpStatusCode.NotFound, "Fant ikke personen i Arena")

        val sakMedSisteVedtakOgMaksdato = sakService.hentMaksdatoAapMedVedtakOgSakOgVedtaksfakta(personId)

        // dersom personen finnes i Arena men ikke har aktuelle AAP-vedtak blir ingen sak returnert
        call.respond(HttpStatusCode.OK, MaksdatoMedVedtakResponse(sakMedSisteVedtakOgMaksdato))
    }

}

fun Route.samordning(vedtakService: VedtakService, personService: PersonService, meldekortService: MeldekortService) {
    post("/samordning/person/maksdato") {
        logger.info("Henter maksdato-AAP for samordning på person")
        val request: MaksdatoSamordningRequest = call.receive()
        val personidentifikator = PersonIdentifikator.fromString(request.personidentifikator)
        if (personidentifikator == null) {
            logger.info("Personidentifikator er på et ugyldig format")
            return@post call.respond(HttpStatusCode.BadRequest)
        }
        val personId = personService.hentPersonIdentifikator(personidentifikator)

        val response = personId
            ?.let { vedtakService.hentSisteLøpendeVedtakDetalj(it)?.tilSamordningResponse() }
            ?: MaksdatoSamordningResponse.INGEN // personen finnes ikke i Arena, eller har ingen løpende vedtak

        call.respond(HttpStatusCode.OK, response)
    }

    post("/samordning/meldekort/startuke") {
        logger.info("Henter startuke for siste meldekort for person")
        val request: MeldekortStartukeRequest = call.receive()

        val personidentifikator = PersonIdentifikator.fromString(request.personidentifikator)
        if (personidentifikator == null) {
            logger.info("Personidentifikator er på et ugyldig format")
            return@post call.respond(HttpStatusCode.BadRequest)
        }
        val personId = personService.hentPersonIdentifikator(personidentifikator)
            ?: return@post call.respond(HttpStatusCode.OK, MeldekortStartukeResponse.ingen)

        val response = meldekortService.hentStartukeForSisteMeldekort(personId)?.tilResponse()
            ?: MeldekortStartukeResponse.ingen

        call.respond(status = HttpStatusCode.OK, message = response)
    }

}

fun Route.sak(sakOgVedtakService: SakOgVedtakService) {
    get("/sak/{saksnummer}") {
        val saksnummer = Saksnummer.fromString(call.parameters["saksnummer"])

        if (saksnummer == null) {
            logger.info("Saksnummer er på et ugyldig format")
            return@get call.respond(HttpStatusCode.BadRequest)
        }

        val sak = sakOgVedtakService.hentSakMedVedtak(saksnummer)

        if (sak == null) {
            logger.info("Klarte ikke hente sak for saksnummer $saksnummer")
            return@get call.respond(HttpStatusCode.NotFound)
        }

        /*        tilgangService.medVerifisertSakTilgang(this, saksnummer) { godkjent ->
                    logger.info("Henter sak med vedtak")
                    val sak = sakOgVedtakService.hentSakMedVedtak(godkjent.autorisertSaksnummer)

                    call.respond(status = HttpStatusCode.OK, message = sak?.tilKontrakt() ?: HttpStatusCode.NotFound)
                }*/

        logger.info("Henter sak med vedtak")
        call.respond(status = HttpStatusCode.OK, message = sak.tilKontrakt())
    }
}

fun Route.vedtakForPerson(sakOgVedtakService: SakOgVedtakService, personService: PersonService) {
    post("/person/vedtak") {
        logger.info("Henter alle vedtak for person")
        val request: VedtakForPersonRequest = call.receive()

        val personidentifikator = PersonIdentifikator.fromString(request.personidentifikator)
        if (personidentifikator == null) {
            logger.info("Personidentifikator er på et ugyldig format")
            return@post call.respond(HttpStatusCode.BadRequest)
        }

        val personId = personService.hentPersonIdentifikator(personidentifikator)
            ?: return@post call.respond(HttpStatusCode.NotFound, "Fant ikke personen i Arena")

        val vedtak: List<ArenaVedtak> = sakOgVedtakService.hentVedtakForPerson(personId)
            .map { it.tilKontrakt() }

        /*
                tilgangService.medVerifisertPersonTilgang(this, personidentifikator) { godkjent ->
                    val vedtak: List<ArenaVedtak> = sakOgVedtakService.hentVedtakForPerson(godkjent.autorisertPerson)
                        .map { it.tilKontrakt() }

                    call.respond(HttpStatusCode.OK, vedtak)
                }
        */

        call.respond(HttpStatusCode.OK, vedtak)
    }

    post("/person/vedtak/detaljert") {
        logger.info("Henter alle vedtak med detalj for person")
        val request: VedtakForPersonRequest = call.receive()

        val personidentifikator = PersonIdentifikator.fromString(request.personidentifikator)
        if (personidentifikator == null) {
            logger.info("Personidentifikator er på et ugyldig format")
            return@post call.respond(HttpStatusCode.BadRequest)
        }

        val personId = personService.hentPersonIdentifikator(personidentifikator)
            ?: return@post call.respond(HttpStatusCode.NotFound, "Fant ikke personen i Arena")

        val vedtak: List<ArenaVedtakMedDetaljer> = sakOgVedtakService.hentVedtakDetaljerForPerson(personId)
            .map { it.tilKontrakt() }

        call.respond(HttpStatusCode.OK, vedtak)
    }
}

fun Route.lopendeVedtak(vedtakService: VedtakService, personService: PersonService) {
    post("/person/vedtak/lopende") {
        logger.info("Sjekker om person har løpende AAP-vedtak i Arena")
        val request: VedtakForPersonRequest = call.receive()

        val personidentifikator = PersonIdentifikator.fromString(request.personidentifikator)
        if (personidentifikator == null) {
            logger.info("Personidentifikator er på et ugyldig format")
            return@post call.respond(HttpStatusCode.BadRequest)
        }

        // Ukjent person i Arena betyr at personen ikke har løpende vedtak, ikke en feil
        val personId = personService.hentPersonIdentifikator(personidentifikator)
            ?: return@post call.respond(HttpStatusCode.OK, LopendeVedtakResponse.nei)

        val harLøpendeVedtak = vedtakService.harLøpendeVedtak(personId, LocalDate.now())
        val response = if (harLøpendeVedtak) LopendeVedtakResponse.ja else LopendeVedtakResponse.nei
        call.respond(HttpStatusCode.OK, response)
    }
}

fun Route.telleverk(telleverkService: TelleverkService, personService: PersonService) {
    post("/telleverk") {
        logger.info("Henter telleverk")
        val request: TellerRequest = call.receive()

        val personidentifikator = PersonIdentifikator.fromString(request.personidentifikator)
        if (personidentifikator == null) {
            logger.info("Personidentifikator er på et ugyldig format")
            return@post call.respond(HttpStatusCode.BadRequest)
        }
        val personId = personService.hentPersonIdentifikator(personidentifikator)
            ?: return@post call.respond(HttpStatusCode.NotFound, "Fant ikke personen i Arena")

        val telleverk = telleverkService.hentTelleverkForPerson(personId)
            ?: return@post call.respond(HttpStatusCode.NotFound, "Fant ikke telleverk for personen i Arena")
        call.respond(status = HttpStatusCode.OK, message = telleverk)
    }
}

fun Route.utbetalinger(posteringService: PosteringService, personService: PersonService) {
    post("/utbetalinger/siste") {
        logger.info("Henter maksdato-AAP for saksliste")
        val request: SisteUtbetalingerRequest = call.receive()

        val personidentifikator = PersonIdentifikator.fromString(request.personidentifikator)
        if (personidentifikator == null) {
            logger.info("Personidentifikator er på et ugyldig format")
            return@post call.respond(HttpStatusCode.BadRequest)
        }
        val personId = personService.hentPersonIdentifikator(personidentifikator)
            ?: return@post call.respond(HttpStatusCode.NotFound, "Fant ikke personen i Arena")

        val utbetaling = posteringService.hentSisteAapUtbetalingForPerson(personId)

        // returnerer tom liste dersom personen ikke har AAP-utbetalinger i Arena
        call.respond(HttpStatusCode.OK, SisteUtbetalingerResponse(utbetaling))
    }
}

fun Route.unntaksvurderingskandidater(unntaksvurderingskandidatService: UnntaksvurderingskandidatService) {
    get("/unntaksvurderingskandidater") {
        logger.info("Henter kandidater for vurdering av unntak etter § 11-12")
        val kandidater = unntaksvurderingskandidatService.hentKandidater()
        logger.info("Fant {} kandidater for vurdering av unntak", kandidater.size)

        call.respond(HttpStatusCode.OK, UnntaksvurderingskandidaterResponse(kandidater.map { it.tilKontrakt() }))
    }
}
