package no.nav.aap.arenaoppslag

import io.ktor.client.plugins.*
import io.ktor.http.*
import no.nav.aap.arenaoppslag.client.ArenaOppslagGateway.Companion.withTestServer
import no.nav.aap.arenaoppslag.database.H2TestBase
import no.nav.aap.arenaoppslag.kontrakt.apiv1.VedtakForPersonRequest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class LopendeVedtakApiTest : H2TestBase("flyway/minimumtest", "flyway/eksisterer", "flyway/historikkapi") {

    private fun harLopendeVedtak(personidentifikator: String): Boolean {
        var svar: Boolean? = null
        withTestServer(h2) { gateway ->
            svar = gateway.hentLopendeVedtak(VedtakForPersonRequest(personidentifikator)).harLopendeVedtak
        }
        return requireNotNull(svar)
    }

    @Test
    fun `ukjent person har ikke løpende vedtak`() {
        assertThat(harLopendeVedtak("00000000007")).isFalse
    }

    @Test
    fun `person uten vedtak har ikke løpende vedtak`() {
        assertThat(harLopendeVedtak("00000023006")).isFalse
    }

    @Test
    fun `ugyldig personidentifikator gir 400`() {
        withTestServer(h2) { gateway ->
            val feil = runCatching {
                gateway.hentLopendeVedtak(VedtakForPersonRequest("1231231231a"))
            }.exceptionOrNull() as? ClientRequestException

            assertThat(feil).isNotNull
            assertThat(feil!!.response.status).isEqualTo(HttpStatusCode.BadRequest)
        }
    }

    @Test
    fun `vedtak der dagens dato ligger mellom fra og til er løpende`() {
        assertThat(harLopendeVedtak("00000023001")).isTrue
    }

    @Test
    fun `vedtak uten til-dato og med fra-dato i fortiden er løpende`() {
        assertThat(harLopendeVedtak("00000023002")).isTrue
    }

    @Test
    fun `utløpt vedtak er ikke løpende`() {
        assertThat(harLopendeVedtak("00000023003")).isFalse
    }

    @Test
    fun `vedtak som starter i fremtiden er ikke løpende`() {
        assertThat(harLopendeVedtak("00000023004")).isFalse
    }

    @Test
    fun `stanset vedtak er ikke løpende fordi Arena setter til-dato ved stans`() {
        assertThat(harLopendeVedtak("00000023005")).isFalse
    }

    @Test
    fun `iverksatt forlengelse som starter i fremtiden skjuler ikke vedtaket som gjelder nå`() {
        assertThat(harLopendeVedtak("00000023007")).isTrue
    }
}
