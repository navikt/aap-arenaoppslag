package no.nav.aap.arenaoppslag

import no.nav.aap.arenaoppslag.client.ArenaOppslagGateway.Companion.withTestServer
import no.nav.aap.arenaoppslag.database.H2TestBase
import no.nav.aap.arenaoppslag.kontrakt.apiv1.GjeldendeVedtak
import no.nav.aap.arenaoppslag.kontrakt.apiv1.Kvotetype
import no.nav.aap.arenaoppslag.kontrakt.apiv1.Unntaksvurderingskandidat
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class UnntaksvurderingskandidatApiTest : H2TestBase("flyway/unntaksvurderingskandidat") {

    // Tjenesten regner dagens dato i Europe/Oslo, mens H2 bruker JVM-ens tidssone. Testen sjekker derfor
    // ikke personer med frist på kanten av vinduet, så den ikke feiler rundt midnatt i CI.
    @Test
    fun `henter kandidater for vurdering av unntak`() {
        withTestServer(h2) { gateway ->
            val idag = LocalDate.now()
            val kandidater = gateway.hentUnntaksvurderingskandidater().kandidater.associateBy { it.saksnummer }

            assertThat(kandidater["2023-30001"]).isEqualTo(
                Unntaksvurderingskandidat(
                    saksnummer = "2023-30001",
                    kvotetype = Kvotetype.ORDINAER,
                    maxdatoOrdinaer = idag.plusDays(30),
                    maxdatoUnntak = idag.plusDays(760),
                    gjeldendeVedtak = GjeldendeVedtak(
                        vedtakId = 3000101,
                        statuskode = "IVERK",
                        fraDato = idag.minusDays(700),
                        tilDato = idag.plusDays(30),
                    ),
                )
            )
            assertThat(kandidater["2022-30005"]).isEqualTo(
                Unntaksvurderingskandidat(
                    saksnummer = "2022-30005",
                    kvotetype = Kvotetype.UNNTAK,
                    maxdatoOrdinaer = idag.minusDays(300),
                    maxdatoUnntak = idag.plusDays(430),
                    gjeldendeVedtak = GjeldendeVedtak(
                        vedtakId = 3000501,
                        statuskode = "IVERK",
                        fraDato = idag.minusDays(300),
                        tilDato = idag.plusDays(40),
                    ),
                )
            )
            assertThat(kandidater["2023-30112"]?.gjeldendeVedtak?.vedtakId).isEqualTo(3011201)
            assertThat(kandidater["2023-30112"]?.kvotetype).isEqualTo(Kvotetype.ORDINAER)

            assertThat(kandidater.keys).doesNotContain(
                "2023-30003", // avslag registrert frem i tid
                "2023-30004", // innvilget unntak registrert på stans frem i tid
                "2021-30006", // vedtaket går allerede til maksdato for unntak
                "2022-30007", // innvilget unntak uten maksdato for unntak
                "2023-30008", // avslag på løpende vedtak
                "2023-30009", // passert
                "2023-30010", // ferdig avklart
                "2023-30011", // nyeste vedtak er ferdig avklart
                "2019-30012", // gammel sak
                "2023-30013", // stanset
                "2022-30016", // ny vurdering registrert frem i tid
                "2023-30017", // mangler til-dato
                "2023-30018", // nyeste vedtak mangler til-dato
                "2023-30019", // til-dato etter vinduet
            )
        }
    }
}
