-- Eksempelspørring for å finne alle vedtak som kan være signifikant for om
-- personen kan tas inn i Kelvin eller ikke.

-- kreves i arena-q1:
-- alter session set current_schema = "ARENA_TILGANG_AAP";

-- antall unike personer totalt i den signifikante arena-historikken
WITH relevante_aap_vedtak AS (SELECT v.sak_id,
                                     v.vedtak_id,
                                     v.aar,
                                     v.lopenrvedtak,
                                     v.lopenrsak,
                                     v.vedtakstatuskode,
                                     v.vedtaktypekode,
                                     v.fra_dato AS fra_dato,
                                     v.til_dato AS til_dato,
                                     v.rettighetkode,
                                     v.aktfasekode,
                                     v.utfallkode,
                                     v.reg_dato,
                                     v.mod_dato,
                                     v.person_id
                              FROM vedtak v
                              WHERE v.utfallkode = 'JA'
                                AND v.vedtakstatuskode IN ('IVERK', 'AVSLU')
                                AND v.rettighetkode = 'AAP'
                                AND fra_dato IS NOT NULL
                                AND til_dato IS NOT NULL
                                AND fra_dato <= til_dato
                                AND vedtaktypekode IN ('O', 'E', 'G')
                                AND til_dato >= DATE '2025-06-03'
                                AND v.mod_dato >= DATE '2022-12-06'),
     relevante_aap_vedtak_under_behandling AS (SELECT v.sak_id,
                                                      v.vedtak_id,
                                                      v.aar,
                                                      v.lopenrvedtak,
                                                      v.lopenrsak,
                                                      v.vedtakstatuskode,
                                                      v.vedtaktypekode,
                                                      v.fra_dato AS fra_dato,
                                                      v.til_dato AS til_dato,
                                                      v.rettighetkode,
                                                      v.aktfasekode,
                                                      v.utfallkode,
                                                      v.reg_dato,
                                                      v.mod_dato,
                                                      v.person_id
                                               FROM vedtak v
                                               WHERE v.rettighetkode = 'AAP'
                                                 AND v.vedtaktypekode IN ('O', 'E', 'G')
                                                 AND v.vedtakstatuskode IN ('OPPRE', 'MOTAT', 'REGIS', 'INNST')
                                                 AND NOT (
                                                   (til_dato IS NOT NULL AND fra_dato IS NOT NULL)
                                                       AND fra_dato > til_dato
                                                   )
                                                 AND (v.til_dato IS NULL OR v.til_dato >= DATE '2025-06-03')
                                                 AND (v.utfallkode IS NULL OR v.utfallkode != 'AVBRUTT')
                                                 AND (
                                                   (v.utfallkode IS NULL AND v.mod_dato > DATE '2026-06-02')
                                                       OR (
                                                       v.utfallkode = 'NEI'
                                                           AND vedtakstatuskode IN ('OPPRE', 'MOTAT', 'REGIS', 'INNST')
                                                           AND v.mod_dato > DATE '2026-06-02'
                                                       )
                                                       OR (v.utfallkode = 'JA' AND v.mod_dato >= DATE '2022-12-06')
                                                   )),
     stanser_paa_aap AS (SELECT v.sak_id,
                                v.vedtak_id,
                                v.aar,
                                v.lopenrvedtak,
                                v.lopenrsak,
                                v.vedtakstatuskode,
                                v.vedtaktypekode,
                                v.fra_dato AS fra_dato,
                                v.til_dato AS til_dato,
                                v.rettighetkode,
                                v.aktfasekode,
                                v.utfallkode,
                                v.reg_dato,
                                v.mod_dato,
                                v.person_id
                         FROM vedtak v
                         WHERE (
                             v.utfallkode IS NULL
                                 OR v.utfallkode = 'JA'
                                 OR (
                                 v.utfallkode = 'NEI'
                                     AND vedtakstatuskode IN ('OPPRE', 'MOTAT', 'REGIS', 'INNST')
                                 )
                             )
                           AND v.rettighetkode = 'AAP'
                           AND NOT (
                             (til_dato IS NOT NULL AND fra_dato IS NOT NULL)
                                 AND fra_dato > til_dato
                             )
                           AND (
                             (fra_dato IS NOT NULL OR til_dato IS NOT NULL)
                                 OR vedtakstatuskode IN ('OPPRE', 'MOTAT', 'REGIS', 'INNST')
                             )
                           AND vedtaktypekode = 'S'
                           AND (
                             (v.til_dato IS NOT NULL AND til_dato >= DATE '2025-06-03')
                                 OR (
                                 til_dato IS NULL
                                     AND (fra_dato IS NULL OR fra_dato >= DATE '2024-08-20')
                                     AND NOT (
                                     til_dato IS NULL
                                         AND reg_user IS NOT NULL
                                         AND reg_user = 'GRENSESN'
                                         AND begrunnelse IS NOT NULL
                                         AND begrunnelse =
                                             'Arbeidsavklaringspenger er stanset da til-dato for vedtaket er passert.'
                                     )
                                 )
                             )
                           AND NOT (
                             (v.utfallkode IS NULL OR v.utfallkode = 'NEI')
                                 AND v.mod_dato <= DATE '2026-06-02'
                             )
                           AND v.mod_dato >= DATE '2022-12-06'),
     relevante_11_5_vedtak AS (SELECT v.sak_id,
                                      v.vedtak_id,
                                      v.aar,
                                      v.lopenrvedtak,
                                      v.lopenrsak,
                                      v.vedtakstatuskode,
                                      v.vedtaktypekode,
                                      v.fra_dato AS fra_dato,
                                      v.til_dato AS til_dato,
                                      v.rettighetkode,
                                      v.aktfasekode,
                                      v.utfallkode,
                                      v.reg_dato,
                                      v.mod_dato,
                                      v.person_id
                               FROM vedtak v
                               WHERE v.rettighetkode = 'AA115'
                                 AND v.utfallkode IS NULL
                                 AND v.mod_dato >= DATE '2026-06-02'),
     relevante_klager AS (SELECT v.sak_id,
                                 v.vedtak_id,
                                 v.aar,
                                 v.lopenrvedtak,
                                 v.lopenrsak,
                                 v.vedtakstatuskode,
                                 v.vedtaktypekode,
                                 CAST(NULL AS DATE)                    AS fra_dato,
                                 TO_DATE(vf.vedtakverdi, 'DD-MM-YYYY') AS til_dato,
                                 v.rettighetkode,
                                 v.aktfasekode,
                                 v.utfallkode,
                                 v.reg_dato,
                                 v.mod_dato,
                                 v.person_id
                          FROM vedtak v
                                   LEFT JOIN vedtakfakta vf
                                             ON vf.vedtak_id = v.vedtak_id
                                                 AND vf.vedtakfaktakode = 'INNVF'
                          WHERE v.rettighetkode IN ('KLAG1', 'KLAG2')
                            AND (v.utfallkode IS NULL OR v.utfallkode NOT IN ('AVBRUTT', 'TRUKK'))
                            AND (
                              vf.vedtakverdi IS NULL
                                  OR TO_DATE(vf.vedtakverdi, 'DD-MM-YYYY') >= DATE '2026-09-08'
                              )
                            AND (v.utfallkode IS NOT NULL OR v.mod_dato > DATE '2025-12-02')
                            AND v.mod_dato >= DATE '2023-12-05'),
     relevante_anker AS (SELECT v.sak_id,
                                v.vedtak_id,
                                v.aar,
                                v.lopenrvedtak,
                                v.lopenrsak,
                                v.vedtakstatuskode,
                                v.vedtaktypekode,
                                CAST(NULL AS DATE) AS fra_dato,
                                CAST(NULL AS DATE) AS til_dato,
                                v.rettighetkode,
                                v.aktfasekode,
                                v.utfallkode,
                                v.reg_dato,
                                v.mod_dato,
                                v.person_id
                         FROM vedtak v
                                  LEFT JOIN vedtakfakta vf
                                            ON vf.vedtak_id = v.vedtak_id
                                                AND vf.vedtakfaktakode = 'INNVF'
                         WHERE v.rettighetkode = 'ANKE'
                           AND (v.utfallkode IS NULL OR v.utfallkode NOT IN ('AVBRUTT', 'TRUKK'))
                           AND (
                             vf.vedtakverdi IS NULL
                                 OR TO_DATE(vf.vedtakverdi, 'DD-MM-YYYY') >= DATE '2025-12-02'
                             )
                           AND (v.utfallkode IS NOT NULL OR v.mod_dato > DATE '2025-12-02')
                           AND v.mod_dato >= DATE '2023-12-05')
SELECT COUNT(DISTINCT person_id) AS antall_personer
FROM (SELECT person_id
      FROM relevante_aap_vedtak
      UNION ALL
      SELECT person_id
      FROM relevante_aap_vedtak_under_behandling
      UNION ALL
      SELECT person_id
      FROM stanser_paa_aap
      UNION ALL
      SELECT person_id
      FROM relevante_11_5_vedtak
      UNION ALL
      SELECT person_id
      FROM relevante_klager
      UNION ALL
      SELECT person_id
      FROM relevante_anker) resultater;
