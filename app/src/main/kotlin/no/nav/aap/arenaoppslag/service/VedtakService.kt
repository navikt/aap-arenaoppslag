package no.nav.aap.arenaoppslag.service

import no.nav.aap.arenaoppslag.database.VedtakRepository
import no.nav.aap.arenaoppslag.database.VedtakfaktaRepository
import no.nav.aap.arenaoppslag.modeller.ArenaVedtakMedMaxdato
import no.nav.aap.arenaoppslag.modeller.ArenaPersonId
import java.time.LocalDate

class VedtakService(
    private val vedtakRepository: VedtakRepository,
    private val vedtakfaktaRepository: VedtakfaktaRepository,
) {
    fun hentSisteLøpendeVedtakDetalj(personId: ArenaPersonId): ArenaVedtakMedMaxdato? {
        val sakMedVedtak = vedtakRepository.hentSisteLøpendeVedtakDetalj(personId)

        val vedtakfakta = sakMedVedtak?.vedtakId?.let { vedtakId ->
            vedtakfaktaRepository.hentForVedtakIder(listOf(vedtakId))[vedtakId]
        }
        val unntakInnvilget = vedtakfakta?.firstOrNull { it.kode == "UNNTAKAAP" }?.somBooleanVerdi()
        val unntaksdato = vedtakfakta?.firstOrNull { it.kode == "AAPVILKUNN" }?.somDatoVerdi()
        // forekommer i Arena at unntaket er ikke innvilget, men datoen er likevel satt
        val korrigertUnntaksdato = if (unntakInnvilget == false) null else unntaksdato

        return sakMedVedtak?.copy(
            unntaksvilkaarGjelderFra = korrigertUnntaksdato,
            unntaksvilkaarInnvilget = unntakInnvilget,
        )
    }

    fun harLøpendeVedtak(personId: ArenaPersonId, dato: LocalDate): Boolean {
        // Spørringen gir bare det nyeste gyldige vedtaket, ikke om det gjelder på datoen.
        // Stans håndteres ved at Arena setter til_dato på det stansede vedtaket.
        val vedtak = vedtakRepository.hentSisteLøpendeVedtakDetalj(personId) ?: return false
        val fraOgMed = vedtak.fraOgMed ?: return false
        val tilDato = vedtak.tilDato ?: LocalDate.MAX // til_dato = null betyr åpen periode
        return dato in fraOgMed..tilDato
    }
}
