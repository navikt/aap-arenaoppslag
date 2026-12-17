package no.nav.aap.arenaoppslag.service

import no.nav.aap.arenaoppslag.database.VedtakRepository
import no.nav.aap.arenaoppslag.database.VedtakfaktaRepository
import no.nav.aap.arenaoppslag.modeller.ArenaVedtakMedMaxdato
import no.nav.aap.arenaoppslag.modeller.ArenaPersonId
import no.nav.aap.arenaoppslag.modeller.SakId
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

    fun hentSisteKvotebrukendeAapVedtakPåSak(
        personId: ArenaPersonId,
        søknadMottattDato: LocalDate,
        sakId: SakId,
    ): ArenaVedtakMedMaxdato? =
        vedtakRepository.hentSisteKvotebrukendeAapVedtakInnen52Uker(
            personId = personId,
            sakId = sakId,
            tilDatoEtter = søknadMottattDato.minusWeeks(UKER_FOR_ORDINÆR_AAP),
        )

    fun harLøpendeVedtak(personId: ArenaPersonId, dato: LocalDate): Boolean =
        vedtakRepository.hentGjeldendeAapVedtakForPersonPåDato(personId, dato) != null

    fun harVedtakUnderBehandling(personId: ArenaPersonId, dato: LocalDate): Boolean {
        return vedtakRepository.hentVedtakUnderBehandlingEndretSisteHalvår(personId, dato).isNotEmpty()
    }

    private companion object {
        const val UKER_FOR_ORDINÆR_AAP = 52L
    }
}
