package no.nav.aap.arenaoppslag.database

import no.nav.aap.arenaoppslag.database.VedtakRepository.Companion.mapperForArenaVedtakDetalj
import no.nav.aap.arenaoppslag.modeller.ArenaVedtakMedMaxdato
import org.intellij.lang.annotations.Language
import java.sql.Date
import java.time.LocalDate
import javax.sql.DataSource

class UnntaksvurderingskandidatRepository(private val dataSource: DataSource) {

    /**
     * Henter siste løpende AAP-vedtak per person i aktivitetsfase UA eller AU, der til-dato på vedtaket er
     * innenfor perioden. Klassifiseringen av kandidatene skjer i tjenesten.
     */
    fun hentLøpendeVedtakMedFristIPerioden(fraOgMed: LocalDate, tilOgMed: LocalDate): List<ArenaVedtakMedMaxdato> {
        return dataSource.connection.use { con ->
            con.createParameterizedQuery(selectLøpendeVedtakMedFristIPerioden).use { preparedStatement ->
                preparedStatement.setDate(1, Date.valueOf(fraOgMed))
                preparedStatement.setDate(2, Date.valueOf(tilOgMed))
                preparedStatement.executeQuery().map { mapperForArenaVedtakDetalj(it) }
            }
        }
    }

    companion object {
        @Language("OracleSql")
        internal val selectLøpendeVedtakMedFristIPerioden = """
            WITH nyeste_vedtak AS (
                SELECT sak_id, vedtak_id, lopenrvedtak, vedtaktypekode, aktfasekode, vedtakstatuskode,
                       fra_dato, til_dato, rettighetkode, utfallkode FROM (
                    SELECT v.sak_id,
                        v.vedtak_id,
                        v.lopenrvedtak,
                        v.vedtaktypekode,
                        v.aktfasekode,
                        v.vedtakstatuskode,
                        v.fra_dato,
                        v.til_dato,
                        v.rettighetkode,
                        v.utfallkode,
                        ROW_NUMBER() OVER (PARTITION BY v.person_id ORDER BY v.til_dato DESC NULLS FIRST, v.vedtak_id DESC) as rn
                    FROM vedtak v
                    WHERE v.rettighetkode = 'AAP'
                        AND v.utfallkode = 'JA'
                        AND v.vedtakstatuskode IN ('IVERK','AVSLU')
                        AND v.vedtaktypekode IN ('O', 'E', 'G')
                        -- ignorer ugyldiggjorte vedtak og etterregistrerte vedtak:
                        AND v.fra_dato IS NOT NULL
                        AND NOT ((v.fra_dato IS NOT NULL and v.til_dato IS NOT NULL) AND v.fra_dato > v.til_dato)
                        -- Bare løpende vedtak er aktuelle. Siden nyeste vedtak velges etter synkende til_dato,
                        -- endrer ikke filteret hvilket vedtak som er nyeste, men det gir langt færre rader å sortere.
                        -- Vedtak uten til_dato må være med i rangeringen, ellers velges et eldre vedtak som nyeste.
                        AND (v.til_dato IS NULL OR v.til_dato >= ?)
                ) WHERE rn = 1
                    -- Øvre grense og fasefilter må ligge etter valget av nyeste vedtak, ellers kan et eldre
                    -- vedtak velges for en person som har et nyere vedtak utenfor perioden eller i en annen fase.
                    -- Filtrerer på til_dato før joinen, så maksdato bare hentes for kandidatene. Ordinære vedtak
                    -- går ikke forbi ordinær maksdato, så til_dato i perioden fanger også kandidatene der
                    -- maksdato er i perioden. Vedtak uten til_dato er en datafeil og faller bort her.
                    AND til_dato <= ?
                    AND aktfasekode IN ('UA', 'AU')
            )
            SELECT nv.sak_id, s.aar, s.lopenrsak, nv.vedtak_id, nv.lopenrvedtak, nv.vedtaktypekode, nv.aktfasekode,
                nv.vedtakstatuskode, nv.fra_dato, nv.til_dato, nv.rettighetkode, nv.utfallkode,
                vmd.max_dato, vmd.max_unntak_dato
            FROM nyeste_vedtak nv
                JOIN v_vedtak_maxdato vmd ON vmd.vedtak_id = nv.vedtak_id
                JOIN sak s ON s.sak_id = nv.sak_id
        """.trimIndent()
    }
}
