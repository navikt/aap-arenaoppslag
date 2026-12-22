package no.nav.aap.arenaoppslag

import no.nav.aap.arenaoppslag.client.ArenaOppslagGateway.Companion.withTestServer
import no.nav.aap.arenaoppslag.database.H2TestBase
import no.nav.aap.arenaoppslag.kontrakt.apiv1.MaksdatoSamordningRequest
import no.nav.aap.arenaoppslag.kontrakt.apiv1.MaksdatoSamordningResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SamordningSisteVedtak
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SamordningVedtakStatus
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class SamordningApiTest : H2TestBase("flyway/saklistetest") {

    @Test
    fun `Henter ut maksdato by fodselsnummer, ukjent person`() {
        withTestServer(h2) { gateway ->
            val result = runCatching {
                gateway.hentMaksdatoSamordningByPerson(
                    MaksdatoSamordningRequest("00000000007")
                )
            }
            assertThat(result.isSuccess)
            assertThat(result.getOrThrow().sisteAktuelleVedtak).isNull()
        }
    }

    @Test
    fun `Henter ut maksdato by fodselsnummer, person uten AAP-vedtak ikke i Stans`() {
        withTestServer(h2) { gateway ->
            val maksdatoForUkjenteSaker = gateway.hentMaksdatoSamordningByPerson(
                MaksdatoSamordningRequest("00000000008")
            )
            assertThat(maksdatoForUkjenteSaker.sisteAktuelleVedtak).isNull()
        }
    }

    @Test
    fun `Henter ut maksdato by fodselsnummer, person med Stans-vedtak får siste løpende vedtak`() {
        withTestServer(h2) { gateway ->
            val maksdatoForPersonMedStans = gateway.hentMaksdatoSamordningByPerson(
                MaksdatoSamordningRequest("00000000100")
            )
            val expected = SamordningSisteVedtak(
                vedtakId = 1101,
                saknummer = "2022-1102",
                maksdato = LocalDate.of(2026, 6, 30),
                status = SamordningVedtakStatus.LØPENDE,
                harForlengelseEtter11_12 = false,
                vedtakTil = LocalDate.of(2026, 6, 30),
            )
            assertThat(maksdatoForPersonMedStans.sisteAktuelleVedtak).isEqualTo(expected)
        }
    }

    @Test
    fun `Henter ut maksdato by fodselsnummer, kjente saker`() {
        withTestServer(h2) { gateway ->
            // FakePdlGateway ekkoer fnr-en, slik at PersonService kan slå opp uten å gå mot PDL.
            val maksdatoForKjenteSaker = gateway.hentMaksdatoSamordningByPerson(
                MaksdatoSamordningRequest("00000000102")
            )

            assertThat(maksdatoForKjenteSaker.sisteAktuelleVedtak?.vedtakId).isEqualTo(1122)
            assertThat(maksdatoForKjenteSaker.sisteAktuelleVedtak?.vedtakTil).isEqualTo(LocalDate.of(2027, 1, 1))
        }
    }

    @Test
    fun `Henter ikke ut maksdato når vedtaket slutter lenge før maksdato`() {
        withTestServer(h2) { gateway ->
            val respons = gateway.hentMaksdatoSamordningByPerson(
                MaksdatoSamordningRequest("00000000104")
            )

            assertThat(respons.sisteAktuelleVedtak?.vedtakId).isEqualTo(1141)
            assertThat(respons.sisteAktuelleVedtak?.vedtakTil).isEqualTo(LocalDate.of(2023, 6, 30))
            assertThat(respons.sisteAktuelleVedtak?.maksdato).isNull()
        }
    }

}
