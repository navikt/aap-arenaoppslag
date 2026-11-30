package no.nav.aap.arenaoppslag.database

import no.nav.aap.arenaoppslag.database.DbDato.fraDato
import no.nav.aap.arenaoppslag.modeller.ArenaVedtak
import no.nav.aap.arenaoppslag.modeller.ArenaPersonId
import org.intellij.lang.annotations.Language
import java.sql.Connection
import java.sql.Date
import java.sql.ResultSet
import java.time.LocalDate
import javax.sql.DataSource

class HistorikkRepository(private val dataSource: DataSource) {

    fun hentAlleSignifikanteVedtakForPerson(
        arenaPersonId: ArenaPersonId, søknadMottattPå: LocalDate
    ): List<ArenaVedtak> {
        return dataSource.connection.use { con ->
            hentAlleSignifikanteVedtakForPerson(arenaPersonId.id, søknadMottattPå, con)
        }
    }

    companion object {

        // S1a: Hent alle AAP-vedtak med relevant historikk for personen, utenom stanser og vedtak som er under behandling
        // OBS 1: tabellen i Prod har forekomster av at til_dato er før fra_dato.
        // De kalles for "ugyldiggjorte vedtak", og for "deaktiverte saker". Vi ekskluderer disse vedtakene her.
        // OBS 2: De samme feltene kan være (null, null). Dette er "etterregistrerte vedtak" som er opprettet i
        // forbindelse med spesialutbetaling for perioder hvor det allerede finnes et ytelsesvedtak i Arena, AAP,
        // dagpenger eller tiltakspenger. Vi ekskluderer også disse vedtakene her, ettersom det altså finnes et ordinært
        // vedtak i samme periode.
        @Language("OracleSql")
        val selectKunRelevanteAapVedtak = """
        SELECT
            ${vedtakKolonner()}
        FROM 
              vedtak v 
        WHERE v.person_id = ?
          AND v.utfallkode = 'JA' -- NEI og AVBRUTT er ikke relevante
          AND v.vedtakstatuskode IN ('IVERK', 'AVSLU')
          AND v.rettighetkode = 'AAP'
          AND fra_dato IS NOT NULL
          AND til_dato IS NOT NULL
          AND fra_dato <= til_dato -- filtrer ut ugyldiggjorte vedtak
          AND vedtaktypekode IN ('O','E','G')
          AND til_dato >= ? -- vanlig tidsbuffer
          AND v.MOD_DATO >= ? -- ytelse: unngå å løpe gjennom veldig gamle vedtak
        """.trimIndent()


        // S1b: Hent alle AAP-vedtak med relevant historikk for personen, som er under behandling
        @Language("OracleSql")
        val selectKunRelevanteAapVedtakUnderBehandling = """
        SELECT
            ${vedtakKolonner()}
        FROM
              vedtak v
        WHERE v.person_id = ?
          AND v.rettighetkode = 'AAP'
          AND v.vedtaktypekode IN ('O', 'E', 'G')
          AND v.vedtakstatuskode IN ('OPPRE', 'MOTAT', 'REGIS', 'INNST')
          AND NOT ((til_dato IS NOT NULL AND fra_dato IS NOT NULL) AND fra_dato > til_dato) -- filtrer ut ugyldiggjorte vedtak          
          AND (v.til_dato IS NULL OR v.til_dato >= ?)
          -- Utfall AVBRUTT ses helt bort i fra her
          AND (v.utfallkode IS NULL OR v.utfallkode != 'AVBRUTT')
          AND (
              (v.utfallkode IS NULL AND v.mod_dato > ?) -- er ubehandlet, men rimelig nye
            OR
              -- De som er under behandling kan midlertidig ha utfallkode = 'NEI', som senere blir endre til 'JA'
              -- Behold disse en en stund, men ekskluder de som har vært ubehandlet lenge
              (v.utfallkode = 'NEI' AND vedtakstatuskode IN ('OPPRE', 'MOTAT', 'REGIS', 'INNST') AND v.mod_dato > ?)
            OR
              (v.utfallkode = 'JA' AND v.mod_dato >= ?) -- er ikke for gamle til å være relevante
          )
        """.trimIndent()

        // S1c: Hent alle stanser på AAP-vedtak med relevant historikk for personen
        @Language("OracleSql")
        val selectKunStanserPåAAP = """
        SELECT
            ${vedtakKolonner()}
        FROM 
              vedtak v 
        WHERE v.person_id = ?
          -- Kun vedtak som er innvilget eller under behandling. 
          -- De som er under behandling kan midlertidig ha utfallkode = 'NEI', som senere blir endre til 'JA'.
          -- Utfall AVBRUTT ses helt bort i fra her
          AND (v.utfallkode IS NULL OR v.utfallkode = 'JA' OR (v.utfallkode = 'NEI' AND vedtakstatuskode IN ('OPPRE', 'MOTAT', 'REGIS', 'INNST') ) ) 
          AND v.rettighetkode = 'AAP'
          AND NOT ((til_dato IS NOT NULL AND fra_dato IS NOT NULL) AND fra_dato > til_dato) -- filtrer ut ugyldiggjorte vedtak
          AND ((fra_dato IS NOT NULL OR til_dato IS NOT NULL) OR vedtakstatuskode IN ('OPPRE', 'MOTAT', 'REGIS', 'INNST')) -- filtrer ut etterregistrerte vedtak, men behold vedtak som er under behandling
          AND vedtaktypekode = 'S' -- kun stanser
          AND (
                (v.til_dato IS NOT NULL AND til_dato >= ?) -- vanlig tidsbuffer, stansen har til_dato
                  OR
                 -- Bruk ekstra tidsbuffer for åpne Stanser.
                (til_dato IS NULL AND (fra_dato IS NULL OR fra_dato >= ?)
                  -- Ekskluder stansede vedtak som er automatisk stanset kun pga. at til-dato for vedtaket er passert:
                  AND NOT ( til_dato IS NULL AND
                      reg_user IS NOT NULL AND reg_user = 'GRENSESN'
                      AND begrunnelse IS NOT NULL AND begrunnelse = 'Arbeidsavklaringspenger er stanset da til-dato for vedtaket er passert.'
                  )
                )
          )
          AND NOT ((v.utfallkode IS NULL OR v.utfallkode = 'NEI') AND v.mod_dato <= ?) -- opprettet men ikke behandlet på lang tid, ekskluder disse
          AND v.MOD_DATO >= ? -- ytelse: unngå å løpe gjennom veldig gamle vedtak
        """.trimIndent()

        // S2: Hent alle AA115-vedtak med relevant historikk for personen
        @Language("OracleSql")
        val selectKunRelevante11_5Vedtak = """
        SELECT
            ${vedtakKolonner()}
        FROM 
              vedtak v 
        WHERE v.person_id = ?
          AND v.rettighetkode = 'AA115'
          AND v.utfallkode IS NULL -- ikke behandlet enda 
          AND v.MOD_DATO >= ? -- ytelse: unngå å løpe gjennom veldig gamle vedtak
        """.trimIndent()

        // S3: Hent alle AAP-klager med relevant historikk for personen
        // Forbedringsmulighet: Vi kan se bort i fra klag1 for de som har klag2, angitt ved vedtak.vedtak_id_relatert
        @Language("OracleSql")
        val selectKunRelevanteKlager = """
        -- INNVF får alltid en dato-verdi når utfallet av klagen registreres.
        -- Dersom INNVF mangler eller er null, er klagen fortsatt under behandling.
        SELECT
            ${vedtakKolonner(
                fraDato = "CAST(NULL AS DATE)",
                tilDato = "TO_DATE(vf.vedtakverdi, 'DD-MM-YYYY')",
            )}
        FROM
            vedtak v
            LEFT JOIN vedtakfakta vf
                ON vf.vedtak_id = v.vedtak_id
               AND vf.vedtakfaktakode = 'INNVF'
        WHERE
            v.person_id = ?
            AND v.rettighetkode IN ( 'KLAG1', 'KLAG2' )
            AND (v.utfallkode IS NULL OR v.utfallkode NOT IN ( 'AVBRUTT', 'TRUKK' ))
            -- Vi regner klager med null INNVF som åpne. Klager med fersk INNVF-dato regnes også som åpne, pga. det tar tid før AAP-vedtakene registreres.  
            -- Og at det kan komme en ny klage eller anke etter at klagen er behandlet og avslått. Anker sjekkes for seg selv.
            AND (vf.vedtakverdi IS NULL OR TO_DATE(vf.vedtakverdi, 'DD-MM-YYYY') >= ?)
            AND (v.utfallkode IS NOT NULL OR v.mod_dato > ?) -- opprettet men ikke behandlet på lang tid, ekskluder disse
            AND v.MOD_DATO >= ? -- ytelse: unngå å løpe gjennom veldig gamle vedtak
        """.trimIndent()

        // S4: Hent alle AAP-anker med relevant historikk for personen
        @Language("OracleSql")
        val selectKunRelevanteAnker = """
        SELECT
            ${vedtakKolonner(
                fraDato = "CAST(NULL AS DATE)",
                tilDato = "CAST(NULL AS DATE)",
            )}
        FROM
            vedtak v
            LEFT JOIN vedtakfakta vf
                ON vf.vedtak_id = v.vedtak_id
               AND vf.vedtakfaktakode = 'INNVF'
        WHERE
            v.person_id = ?
            AND v.rettighetkode = 'ANKE'
            AND (v.utfallkode IS NULL OR v.utfallkode NOT IN ( 'AVBRUTT', 'TRUKK' ))
            -- Vi regner anker med null INNVF som åpne. Anker med fersk INNVF-dato regnes også som åpne, pga. det tar tid før AAP-vedtakene registreres.  
            -- Og at det kan komme en ny anke etter at anken er behandlet og avslått. 
            AND (vf.vedtakverdi IS NULL OR TO_DATE(vf.vedtakverdi, 'DD-MM-YYYY') >= ?)
            AND (v.utfallkode IS NOT NULL OR v.mod_dato > ?) -- opprettet men ikke behandlet på lang tid, ekskluder disse
            AND v.MOD_DATO >= ? -- ytelse: unngå å løpe gjennom veldig gamle vedtak
        """.trimIndent()

        private fun vedtakKolonner(
            fraDato: String = "v.fra_dato",
            tilDato: String = "v.til_dato",
        ): String = """
            v.sak_id,
            v.vedtak_id,
            v.aar,
            v.lopenrvedtak,
            v.lopenrsak,
            v.vedtakstatuskode,
            v.vedtaktypekode,
            $fraDato AS fra_dato,
            $tilDato AS til_dato,
            v.rettighetkode,
            v.aktfasekode,
            v.utfallkode,
            v.reg_dato,
            v.mod_dato,
            v.person_id
        """.trimIndent()

        const val vanligTidsbufferUker = 78L // 52 uker gjenopptak + 6 måneder tilbakejustering
        const val stansTidsbufferUker = 119L // foreldrepenger med 80% utbetalt, trillinger, alenemor

        const val maksimalTidUbehandletAA115Uker = 26L // maksimal behandlingstid vi regner for AA115-vedtak
        const val maksimalTidUbehandletAAPUker = 26L // maksimal behandlingstid vi regner for AAP-vedtak
        const val nedreGrenseModifisertSidenAAPUker = 52 * 4L // uendret AAP-vedtak over særlig lang tid

        const val klageTidsbufferUker = 12L // buffertid etter klagen er behandlet
        const val ankeTidsbufferUker = 52L // buffertid etter anken er behandlet
        const val maksimalTidUbehandletKlageAnkeUker = 52L // maksimal tid uten utfall for klager og anker
        const val nedreGrenseModifisertSidenKlageAnkeUker = 52 * 3L // uendret KLAN-vedtak over særlig lang tid


        fun hentAlleSignifikanteVedtakForPerson(
            arenaPersonId: Int, søknadMottattPå: LocalDate, connection: Connection
        ): List<ArenaVedtak> {
            val vanligTidsbuffer = Date.valueOf(søknadMottattPå.minusWeeks(vanligTidsbufferUker))
            val stansTidsbuffer = Date.valueOf(søknadMottattPå.minusWeeks(stansTidsbufferUker))
            val klageTidsbuffer = Date.valueOf(søknadMottattPå.minusWeeks(klageTidsbufferUker))
            val ankeTidsbuffer = Date.valueOf(søknadMottattPå.minusWeeks(ankeTidsbufferUker))
            val maksimalTidUbehandletAA115 = Date.valueOf(søknadMottattPå.minusWeeks(maksimalTidUbehandletAA115Uker))
            val maksimalTidUbehandletAAP = Date.valueOf(søknadMottattPå.minusWeeks(maksimalTidUbehandletAAPUker))
            val maksimalTidUbehandletKlageAnke = Date.valueOf(søknadMottattPå.minusWeeks(maksimalTidUbehandletKlageAnkeUker))
            val maksimalTidUendretAAP = Date.valueOf(søknadMottattPå.minusWeeks(nedreGrenseModifisertSidenAAPUker))
            val maksimalTidUendretKlageAnke = Date.valueOf(søknadMottattPå.minusWeeks(nedreGrenseModifisertSidenKlageAnkeUker))

            val query = """
                WITH relevante_aap_vedtak AS (
                    $selectKunRelevanteAapVedtak
                ),
                relevante_aap_vedtak_under_behandling AS (
                    $selectKunRelevanteAapVedtakUnderBehandling
                ),
                stanser_paa_aap AS (
                    $selectKunStanserPåAAP
                ),
                relevante_11_5_vedtak AS (
                    $selectKunRelevante11_5Vedtak
                ),
                relevante_klager AS (
                    $selectKunRelevanteKlager
                ),
                relevante_anker AS (
                    $selectKunRelevanteAnker
                )
                SELECT * FROM relevante_aap_vedtak
                UNION ALL
                SELECT * FROM relevante_aap_vedtak_under_behandling
                UNION ALL
                SELECT * FROM stanser_paa_aap
                UNION ALL
                SELECT * FROM relevante_11_5_vedtak
                UNION ALL
                SELECT * FROM relevante_klager
                UNION ALL
                SELECT * FROM relevante_anker
                ORDER BY aar DESC, lopenrsak DESC, lopenrvedtak DESC
            """.trimIndent()

            connection.createParameterizedQuery(query).use { preparedStatement ->
                var p = 1 // parameter-indeks
                // S1a: AAP-vedtak
                preparedStatement.setInt(p++, arenaPersonId)
                preparedStatement.setDate(p++, vanligTidsbuffer)
                preparedStatement.setDate(p++, maksimalTidUendretAAP)

                // S1b: AAP-vedtak under behandling
                preparedStatement.setInt(p++, arenaPersonId)
                preparedStatement.setDate(p++, vanligTidsbuffer)
                preparedStatement.setDate(p++, maksimalTidUbehandletAAP)
                preparedStatement.setDate(p++, maksimalTidUbehandletAAP)
                preparedStatement.setDate(p++, maksimalTidUendretAAP)

                // S1c: Stansede AAP-vedtak
                preparedStatement.setInt(p++, arenaPersonId)
                preparedStatement.setDate(p++, vanligTidsbuffer)
                preparedStatement.setDate(p++, stansTidsbuffer)
                preparedStatement.setDate(p++, maksimalTidUbehandletAAP)
                preparedStatement.setDate(p++, maksimalTidUendretAAP)

                // S2: 11-5-vedtak
                preparedStatement.setInt(p++, arenaPersonId)
                preparedStatement.setDate(p++, maksimalTidUbehandletAA115)

                // S3: klager
                preparedStatement.setInt(p++, arenaPersonId)
                preparedStatement.setDate(p++, klageTidsbuffer)
                preparedStatement.setDate(p++, maksimalTidUbehandletKlageAnke)
                preparedStatement.setDate(p++, maksimalTidUendretKlageAnke)

                // S4: anker
                preparedStatement.setInt(p++, arenaPersonId)
                preparedStatement.setDate(p++, ankeTidsbuffer)
                preparedStatement.setDate(p++, maksimalTidUbehandletKlageAnke)
                preparedStatement.setDate(p++, maksimalTidUendretKlageAnke)

                val resultSet = preparedStatement.executeQuery()
                return resultSet.map { row -> mapperForArenaVedtak(row) }
            }
        }

        fun mapperForArenaVedtak(row: ResultSet) = ArenaVedtak(
            sakId = row.getString("sak_id"),
            vedtakId = row.getInt("vedtak_id"),
            aar = row.getInt("aar"),
            lopenrvedtak = row.getInt("lopenrvedtak"),
            lopenrSak = row.getInt("lopenrsak"),
            statusKode = row.getString("vedtakstatuskode"),
            vedtaktypeKode = row.getString("vedtaktypekode"),
            fraOgMed = fraDato(row.getDate("fra_dato")),
            tilDato = fraDato(row.getDate("til_dato")),
            rettighetkode = row.getString("rettighetkode"),
            utfallkode = row.getString("utfallkode"),
            aktivitetsfaseKode = row.getString("aktfasekode"),
        )

    }

}
