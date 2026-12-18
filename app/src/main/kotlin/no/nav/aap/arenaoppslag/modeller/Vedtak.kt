package no.nav.aap.arenaoppslag.modeller

import no.nav.aap.arenaoppslag.kontrakt.apiv1.MaksdatoSamordningResponse
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SamordningSisteVedtak
import no.nav.aap.arenaoppslag.kontrakt.apiv1.SamordningVedtakStatus
import no.nav.aap.arenaoppslag.kontrakt.apiv1.VedtakMedMaksdato
import no.nav.aap.arenaoppslag.kontrakt.intern.Status
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import no.nav.aap.arenaoppslag.kontrakt.apiv1.ArenaVedtak as ArenaVedtakKontrakt
import no.nav.aap.arenaoppslag.kontrakt.apiv1.ArenaVedtakMedDetaljer as ArenaVedtakMedDetaljerKontrakt
import no.nav.aap.arenaoppslag.kontrakt.apiv1.ArenaVedtakfakta as ArenaVedtakfaktaKontrakt

data class VedtakStatus(
    val sakId: String,
    val statusKode: Status,
    val periode: Periode
)

data class ArenaVedtak(
    val vedtakId: Int,
    val sakId: String,
    val statusKode: String,
    val vedtaktypeKode: String?,
    val fraOgMed: LocalDate?,
    val tilDato: LocalDate?,
    val rettighetkode: String,
    val utfallkode: String?,
    val aktivitetsfaseKode: String,
    val aar: Int = 0,
    val lopenrvedtak: Int = 0,
    val lopenrSak: Int = 0
) {
    fun tilKontrakt() = ArenaVedtakKontrakt(
        sakId = sakId.toInt(),
        saksnummer = Saksnummer(lopenrSak, aar).toString(),
        statusKode = statusKode,
        vedtaktypeKode = vedtaktypeKode,
        fraOgMed = fraOgMed,
        tilDato = tilDato,
        rettighetkode = rettighetkode,
        utfallkode = utfallkode,
        vedtakId = vedtakId,
        aktivitetsfaseKode = aktivitetsfaseKode,
    )
}

data class ArenaVedtakRad(
    val vedtakId: Int,
    val lopenrvedtak: Int,
    val statusKode: String,
    val statusNavn: String,
    val vedtaktypeKode: String,
    val vedtaktypeNavn: String,
    val aktivitetsfaseKode: String,
    val aktivitetsfaseNavn: String,
    val fraOgMed: LocalDate?,
    val tilDato: LocalDate?,
    val rettighetkode: String,
    val rettighetnavn: String,
    val utfallkode: String?,
    val begrunnelse: String?,
    val saksbehandler: String?,
    val beslutter: String?,
    val relatertVedtak: Int?,
) {
    fun medFakta(
        fakta: List<ArenaVedtakfakta>,
        vilkårsvurderinger: List<ArenaVilkårsvurdering> = emptyList(),
    ) = ArenaVedtakMedDetaljer(
        vedtakId = vedtakId,
        lopenrvedtak = lopenrvedtak,
        statusKode = statusKode,
        statusNavn = statusNavn,
        vedtaktypeKode = vedtaktypeKode,
        vedtaktypeNavn = vedtaktypeNavn,
        aktivitetsfaseKode = aktivitetsfaseKode,
        aktivitetsfaseNavn = aktivitetsfaseNavn,
        fraOgMed = fraOgMed,
        tilDato = tilDato,
        rettighetkode = rettighetkode,
        rettighetnavn = rettighetnavn,
        utfallkode = utfallkode,
        begrunnelse = begrunnelse,
        saksbehandler = saksbehandler,
        beslutter = beslutter,
        relatertVedtak = relatertVedtak,
        fakta = fakta,
        vilkårsvurderinger = vilkårsvurderinger,
    )
}

data class ArenaVedtakMedMaxdato(
    val sakId: Int,
    val vedtakId: Int,
    val opprettetAar: Int,
    val lopenrVedtak: Int,
    val lopenrSak: Int,
    val statusKode: String,
    val vedtaktypeKode: String,
    val aktivitetsfaseKode: String,
    val fraOgMed: LocalDate?,
    val tilDato: LocalDate?,
    val rettighetkode: String,
    val utfallkode: String?,
    val maxdatoUnntak: LocalDate?,
    val maxdatoOrdinaer: LocalDate?,
    val unntaksvilkaarGjelderFra: LocalDate? = null,
    val unntaksvilkaarInnvilget: Boolean? = null,
) {

    fun saksnummer(): Saksnummer = Saksnummer(lopenrSak, opprettetAar)

    fun sakId(): SakId = SakId(sakId)

    fun toKontrakt(): VedtakMedMaksdato =
        VedtakMedMaksdato(
            vedtakId = vedtakId,
            aktfaseKode = aktivitetsfaseKode,
            vedtaktypeKode = vedtaktypeKode,
            vedtakstatuskode = statusKode,
            fra = fraOgMed,
            til = tilDato,
            maxdatoOrdinaer = maxdatoOrdinaer,
            maxdatoUnntak = maxdatoUnntak,
            maxdatoAap = maxdatoUnntak ?: maxdatoOrdinaer,
        )

    fun tilSamordningResponse(): MaksdatoSamordningResponse =
        MaksdatoSamordningResponse(
            SamordningSisteVedtak(
                vedtakId = vedtakId,
                saknummer = saksnummer().toString(),
                maksdato = maxdatoUnntak ?: maxdatoOrdinaer,
                status = SamordningVedtakStatus.fromArenaKode(toKontrakt()),
                harForlengelseEtter11_12 = unntaksvilkaarInnvilget == true,
                vedtakTil = tilDato,
            )
        )

}

data class ArenaVedtakMedDetaljer(
    val vedtakId: Int,
    val lopenrvedtak: Int,
    val statusKode: String,
    val statusNavn: String,
    val vedtaktypeKode: String,
    val vedtaktypeNavn: String,
    val aktivitetsfaseKode: String,
    val aktivitetsfaseNavn: String,
    val fraOgMed: LocalDate?,
    val tilDato: LocalDate?,
    val rettighetkode: String,
    val rettighetnavn: String,
    val utfallkode: String?,
    val begrunnelse: String?,
    val saksbehandler: String?,
    val beslutter: String?,
    val relatertVedtak: Int?,
    val fakta: List<ArenaVedtakfakta>,
    val vilkårsvurderinger: List<ArenaVilkårsvurdering> = emptyList(),
    val institusjonOpphold: InstitusjonOpphold? = null,
    val andreYtelser: List<AnnenYtelse> = emptyList(),
) {

    fun erUgyldiggjort(): Boolean {
        return fraOgMed != null && tilDato != null && tilDato.isBefore(fraOgMed)
    }

    fun erEget11_12VedtakEtter(dato: LocalDate?): Boolean =
        erAap11_12KandidatEtter(dato) && vedtaktypeKode == "O" && utfallkode == "NEI"

    fun erStansvedtakMed11_12Etter(dato: LocalDate?): Boolean =
        erAap11_12KandidatEtter(dato) && vedtaktypeKode == "S" && utfallkode == "JA"

    private fun erAap11_12KandidatEtter(dato: LocalDate?): Boolean =
        fraOgMed != null
                && fraOgMed.isAfter(dato)
                && rettighetkode == "AAP"
                && aktivitetsfaseKode in AKTIVITETSFASER_11_12
                && statusKode in listOf("IVERK", "AVSLU")

    companion object {
        val AKTIVITETSFASER_11_12 = listOf("AU", "UA")
    }

    fun medSamordning(samordning: SamordningMedInstitusjon?) = copy(
        institusjonOpphold = samordning?.institusjonOpphold,
        andreYtelser = samordning?.andreYtelser ?: emptyList(),
    )

    fun tilKontrakt() = ArenaVedtakMedDetaljerKontrakt(
        vedtakId = vedtakId,
        lopenrvedtak = lopenrvedtak,
        statusKode = statusKode,
        statusNavn = statusNavn,
        vedtaktypeKode = vedtaktypeKode,
        vedtaktypeNavn = vedtaktypeNavn,
        aktivitetsfaseKode = aktivitetsfaseKode,
        aktivitetsfaseNavn = aktivitetsfaseNavn,
        fraOgMed = fraOgMed,
        tilDato = tilDato,
        rettighetkode = rettighetkode,
        rettighetnavn = rettighetnavn,
        utfallkode = utfallkode,
        begrunnelse = begrunnelse,
        saksbehandler = saksbehandler,
        beslutter = beslutter,
        relatertVedtak = relatertVedtak,
        fakta = fakta.map { it.tilKontrakt() },
    )
}

data class ArenaVedtakfakta(
    val kode: String,
    val navn: String,
    val verdi: String?,
    val registrertDato: LocalDate,
) {
    companion object {
        private val DATO_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")

        private fun parseDato(verdi: String?): LocalDate? =
            verdi?.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it, DATO_FORMAT) }
    }

    fun tilKontrakt() = ArenaVedtakfaktaKontrakt(
        kode = kode,
        navn = navn,
        verdi = verdi,
        registrertDato = registrertDato,
    )

    fun somIkkeTomVerdi() = verdi?.takeIf { it.isNotBlank() }

    fun somDatoVerdi() = verdi?.let { parseDato(it) }

    fun somBooleanVerdi() = when (verdi) {
        "J" -> true
        "N" -> false
        else -> null
    }
}

data class ArenaVilkårsvurdering(
    val vilkårsvurderingId: Long,
    val vilkårkode: String,
    val begrunnelse: String?,
    val vurdertAv: String?,
    val vilkårnavn: String,
    val erObligatorisk: Boolean,
    val hjelpetekstUrl: String?,
    val lovtekstUrl: String?,
    val rundskrivUrl: String?,
    val statuskode: String,
    val statusnavn: String,
)
