-- Testdata for kandidater til vurdering av unntak etter § 11-12.
-- Datoene er relative til CURRENT_DATE, fordi utvalget alltid regnes fra dagens dato.
-- Brukes av UnntaksvurderingskandidatRepositoryTest og UnntaksvurderingskandidatApiTest.

insert into PERSON (PERSON_ID, FODSELSNR, FORNAVN, ETTERNAVN)
values (30001, '00000030001', 'Test', 'Ordinaer innenfor'),
       (30002, '00000030002', 'Test', 'Ordinaer utenfor'),
       (30003, '00000030003', 'Test', 'Avslag registrert frem i tid'),
       (30004, '00000030004', 'Test', 'Innvilget paa stans frem i tid'),
       (30005, '00000030005', 'Test', 'Unntak innenfor'),
       (30006, '00000030006', 'Test', 'Vedtak til maks unntak'),
       (30007, '00000030007', 'Test', 'Unntak uten maksdato'),
       (30008, '00000030008', 'Test', 'Avslag paa loepende'),
       (30009, '00000030009', 'Test', 'Passert'),
       (30010, '00000030010', 'Test', 'Ferdig avklart'),
       (30011, '00000030011', 'Test', 'Ny fase etter UA'),
       (30012, '00000030012', 'Test', 'To saker'),
       (30013, '00000030013', 'Test', 'Stanset'),
       (30014, '00000030014', 'Test', 'Siste dag i vinduet'),
       (30015, '00000030015', 'Test', 'Frist i dag'),
       (30016, '00000030016', 'Test', 'Ny vurdering frem i tid');

insert into SAK (SAK_ID, SAKSKODE, REG_DATO, REG_USER, MOD_DATO, MOD_USER, TABELLNAVNALIAS,
                 OBJEKT_ID, AAR, LOPENRSAK, SAKSTATUSKODE)
values (30001, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30001, 2023, 30001, 'AKTIV'),
       (30002, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30002, 2023, 30002, 'AKTIV'),
       (30003, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30003, 2023, 30003, 'AKTIV'),
       (30004, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30004, 2023, 30004, 'AKTIV'),
       (30005, 'AA', DATE '2022-01-01', 'TEST', DATE '2022-01-01', 'TEST', 'PERS', 30005, 2022, 30005, 'AKTIV'),
       (30006, 'AA', DATE '2021-01-01', 'TEST', DATE '2021-01-01', 'TEST', 'PERS', 30006, 2021, 30006, 'AKTIV'),
       (30007, 'AA', DATE '2022-01-01', 'TEST', DATE '2022-01-01', 'TEST', 'PERS', 30007, 2022, 30007, 'AKTIV'),
       (30008, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30008, 2023, 30008, 'AKTIV'),
       (30009, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30009, 2023, 30009, 'AKTIV'),
       (30010, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30010, 2023, 30010, 'AKTIV'),
       (30011, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30011, 2023, 30011, 'AKTIV'),
       (30012, 'AA', DATE '2019-01-01', 'TEST', DATE '2019-01-01', 'TEST', 'PERS', 30012, 2019, 30012, 'AVSLU'),
       (30112, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30012, 2023, 30112, 'AKTIV'),
       (30013, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30013, 2023, 30013, 'AKTIV'),
       (30014, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30014, 2023, 30014, 'AKTIV'),
       (30015, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30015, 2023, 30015, 'AKTIV'),
       (30016, 'AA', DATE '2022-01-01', 'TEST', DATE '2022-01-01', 'TEST', 'PERS', 30016, 2022, 30016, 'AKTIV');

insert into VEDTAK (VEDTAK_ID, SAK_ID, PERSON_ID, AAR, LOPENRSAK, LOPENRVEDTAK, VEDTAKSTATUSKODE,
                    VEDTAKTYPEKODE, UTFALLKODE, RETTIGHETKODE, AKTFASEKODE, FRA_DATO, TIL_DATO,
                    DATO_MOTTATT, AETATENHET_BEHANDLER)
values
    -- 30001: ordinær maksdato om 30 dager
    (3000101, 30001, 30001, 2023, 30001, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -700, CURRENT_DATE), DATEADD('DAY', 30, CURRENT_DATE), DATE '2023-01-01', '4402'),
    -- 30002: ordinær maksdato om 85 dager, én dag utenfor vinduet
    (3000201, 30002, 30002, 2023, 30002, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -700, CURRENT_DATE), DATEADD('DAY', 85, CURRENT_DATE), DATE '2023-01-01', '4402'),
    -- 30003: avslag på unntak registrert på eget 11-12-vedtak etter løpende vedtak
    (3000301, 30003, 30003, 2023, 30003, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -700, CURRENT_DATE), DATEADD('DAY', 20, CURRENT_DATE), DATE '2023-01-01', '4402'),
    (3000302, 30003, 30003, 2023, 30003, 2, 'IVERK', 'O', 'NEI', 'AAP', 'UA',
     DATEADD('DAY', 21, CURRENT_DATE), DATEADD('DAY', 50, CURRENT_DATE), DATE '2023-01-01', '4402'),
    -- 30004: innvilget unntak registrert på stansvedtak etter løpende vedtak
    (3000401, 30004, 30004, 2023, 30004, 1, 'IVERK', 'O', 'JA', 'AAP', 'AU',
     DATEADD('DAY', -700, CURRENT_DATE), DATEADD('DAY', 20, CURRENT_DATE), DATE '2023-01-01', '4402'),
    (3000402, 30004, 30004, 2023, 30004, 2, 'IVERK', 'S', 'JA', 'AAP', 'AU',
     DATEADD('DAY', 21, CURRENT_DATE), NULL, DATE '2023-01-01', '4402'),
    -- 30005: innvilget unntak, vedtaket går ut om 40 dager og før maksdato for unntak
    (3000501, 30005, 30005, 2022, 30005, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -300, CURRENT_DATE), DATEADD('DAY', 40, CURRENT_DATE), DATE '2022-01-01', '4402'),
    -- 30006: innvilget unntak, vedtaket går allerede til maksdato for unntak
    (3000601, 30006, 30006, 2021, 30006, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -300, CURRENT_DATE), DATEADD('DAY', 40, CURRENT_DATE), DATE '2021-01-01', '4402'),
    -- 30007: innvilget unntak, men maksdato for unntak mangler
    (3000701, 30007, 30007, 2022, 30007, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -300, CURRENT_DATE), DATEADD('DAY', 40, CURRENT_DATE), DATE '2022-01-01', '4402'),
    -- 30008: avslag på unntak registrert på løpende vedtak (gammel prosedyre)
    (3000801, 30008, 30008, 2023, 30008, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -700, CURRENT_DATE), DATEADD('DAY', 30, CURRENT_DATE), DATE '2023-01-01', '4402'),
    -- 30009: vedtaket er passert
    (3000901, 30009, 30009, 2023, 30009, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -700, CURRENT_DATE), DATEADD('DAY', -5, CURRENT_DATE), DATE '2023-01-01', '4402'),
    -- 30010: ferdig avklart, ikke aktuell for 11-12
    (3001001, 30010, 30010, 2023, 30010, 1, 'IVERK', 'O', 'JA', 'AAP', 'FA',
     DATEADD('DAY', -700, CURRENT_DATE), DATEADD('DAY', 30, CURRENT_DATE), DATE '2023-01-01', '4402'),
    -- 30011: eldre UA-vedtak i vinduet, men nyeste vedtak er ferdig avklart
    (3001101, 30011, 30011, 2023, 30011, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -700, CURRENT_DATE), DATEADD('DAY', 30, CURRENT_DATE), DATE '2023-01-01', '4402'),
    (3001102, 30011, 30011, 2023, 30011, 2, 'IVERK', 'E', 'JA', 'AAP', 'FA',
     DATEADD('DAY', 31, CURRENT_DATE), DATEADD('DAY', 60, CURRENT_DATE), DATE '2023-01-01', '4402'),
    -- 30012: gammel avsluttet sak og ny sak i vinduet, bare den nye skal med
    (3001201, 30012, 30012, 2019, 30012, 1, 'AVSLU', 'O', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -1500, CURRENT_DATE), DATEADD('DAY', -400, CURRENT_DATE), DATE '2019-01-01', '4402'),
    (3011201, 30112, 30012, 2023, 30112, 1, 'IVERK', 'O', 'JA', 'AAP', 'AU',
     DATEADD('DAY', -300, CURRENT_DATE), DATEADD('DAY', 60, CURRENT_DATE), DATE '2023-01-01', '4402'),
    -- 30013: stanset i løpende periode
    (3001301, 30013, 30013, 2023, 30013, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -700, CURRENT_DATE), DATEADD('DAY', 30, CURRENT_DATE), DATE '2023-01-01', '4402'),
    (3001302, 30013, 30013, 2023, 30013, 2, 'IVERK', 'S', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -10, CURRENT_DATE), NULL, DATE '2023-01-01', '4402'),
    -- 30014: ordinær maksdato på siste dag i vinduet (12 uker = 84 dager)
    (3001401, 30014, 30014, 2023, 30014, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -700, CURRENT_DATE), DATEADD('DAY', 84, CURRENT_DATE), DATE '2023-01-01', '4402'),
    -- 30015: ordinær maksdato i dag
    (3001501, 30015, 30015, 2023, 30015, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -700, CURRENT_DATE), CURRENT_DATE, DATE '2023-01-01', '4402'),
    -- 30016: innvilget unntak, men ny vurdering er registrert frem i tid
    (3001601, 30016, 30016, 2022, 30016, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
     DATEADD('DAY', -300, CURRENT_DATE), DATEADD('DAY', 40, CURRENT_DATE), DATE '2022-01-01', '4402'),
    (3001602, 30016, 30016, 2022, 30016, 2, 'IVERK', 'O', 'NEI', 'AAP', 'UA',
     DATEADD('DAY', 41, CURRENT_DATE), DATEADD('DAY', 70, CURRENT_DATE), DATE '2022-01-01', '4402');

insert into V_VEDTAK_MAXDATO (VEDTAK_ID, MAX_DATO, MAX_UNNTAK_DATO)
values (3000101, DATEADD('DAY', 30, CURRENT_DATE), DATEADD('DAY', 760, CURRENT_DATE)),
       (3000201, DATEADD('DAY', 85, CURRENT_DATE), DATEADD('DAY', 815, CURRENT_DATE)),
       (3000301, DATEADD('DAY', 20, CURRENT_DATE), DATEADD('DAY', 750, CURRENT_DATE)),
       (3000401, DATEADD('DAY', 20, CURRENT_DATE), DATEADD('DAY', 750, CURRENT_DATE)),
       (3000501, DATEADD('DAY', -300, CURRENT_DATE), DATEADD('DAY', 430, CURRENT_DATE)),
       (3000601, DATEADD('DAY', -690, CURRENT_DATE), DATEADD('DAY', 40, CURRENT_DATE)),
       (3000701, DATEADD('DAY', -300, CURRENT_DATE), NULL),
       (3000801, DATEADD('DAY', 30, CURRENT_DATE), DATEADD('DAY', 760, CURRENT_DATE)),
       (3000901, DATEADD('DAY', -5, CURRENT_DATE), DATEADD('DAY', 725, CURRENT_DATE)),
       (3001001, DATEADD('DAY', 30, CURRENT_DATE), DATEADD('DAY', 760, CURRENT_DATE)),
       (3001101, DATEADD('DAY', 30, CURRENT_DATE), DATEADD('DAY', 760, CURRENT_DATE)),
       (3001102, DATEADD('DAY', 30, CURRENT_DATE), DATEADD('DAY', 760, CURRENT_DATE)),
       (3001201, DATEADD('DAY', -400, CURRENT_DATE), DATEADD('DAY', 330, CURRENT_DATE)),
       (3011201, DATEADD('DAY', 60, CURRENT_DATE), DATEADD('DAY', 790, CURRENT_DATE)),
       (3001301, DATEADD('DAY', 30, CURRENT_DATE), DATEADD('DAY', 760, CURRENT_DATE)),
       (3001401, DATEADD('DAY', 84, CURRENT_DATE), DATEADD('DAY', 814, CURRENT_DATE)),
       (3001501, CURRENT_DATE, DATEADD('DAY', 730, CURRENT_DATE)),
       (3001601, DATEADD('DAY', -300, CURRENT_DATE), DATEADD('DAY', 430, CURRENT_DATE));

insert into VEDTAKFAKTA (VEDTAK_ID, VEDTAKFAKTAKODE, VEDTAKVERDI, REG_DATO)
values (3000302, 'UNNTAKAAP', 'N', DATE '2023-01-01'),
       (3000402, 'UNNTAKAAP', 'J', DATE '2023-01-01'),
       (3000501, 'UNNTAKAAP', 'J', DATE '2022-01-01'),
       (3000601, 'UNNTAKAAP', 'J', DATE '2021-01-01'),
       (3000701, 'UNNTAKAAP', 'J', DATE '2022-01-01'),
       (3000801, 'UNNTAKAAP', 'N', DATE '2023-01-01'),
       (3001601, 'UNNTAKAAP', 'J', DATE '2022-01-01'),
       (3001602, 'UNNTAKAAP', 'J', DATE '2022-01-01');

-- 30017: løpende vedtak uten til_dato er en datafeil. Repositoryet utelater det.
insert into PERSON (PERSON_ID, FODSELSNR, FORNAVN, ETTERNAVN)
values (30017, '00000030017', 'Test', 'Uten til-dato');

insert into SAK (SAK_ID, SAKSKODE, REG_DATO, REG_USER, MOD_DATO, MOD_USER, TABELLNAVNALIAS,
                 OBJEKT_ID, AAR, LOPENRSAK, SAKSTATUSKODE)
values (30017, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30017, 2023, 30017, 'AKTIV');

insert into VEDTAK (VEDTAK_ID, SAK_ID, PERSON_ID, AAR, LOPENRSAK, LOPENRVEDTAK, VEDTAKSTATUSKODE,
                    VEDTAKTYPEKODE, UTFALLKODE, RETTIGHETKODE, AKTFASEKODE, FRA_DATO, TIL_DATO,
                    DATO_MOTTATT, AETATENHET_BEHANDLER)
values (3001701, 30017, 30017, 2023, 30017, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
        DATEADD('DAY', -700, CURRENT_DATE), NULL, DATE '2023-01-01', '4402');

insert into V_VEDTAK_MAXDATO (VEDTAK_ID, MAX_DATO, MAX_UNNTAK_DATO)
values (3001701, DATEADD('DAY', 30, CURRENT_DATE), DATEADD('DAY', 760, CURRENT_DATE));

-- 30018: gyldig vedtak og nyere vedtak uten til_dato. Vedtaket uten til_dato velges som nyeste,
-- slik at personen utelates i stedet for å bli vurdert på det gyldige vedtaket.
insert into PERSON (PERSON_ID, FODSELSNR, FORNAVN, ETTERNAVN)
values (30018, '00000030018', 'Test', 'Gyldig og uten til-dato');

insert into SAK (SAK_ID, SAKSKODE, REG_DATO, REG_USER, MOD_DATO, MOD_USER, TABELLNAVNALIAS,
                 OBJEKT_ID, AAR, LOPENRSAK, SAKSTATUSKODE)
values (30018, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30018, 2023, 30018, 'AKTIV');

insert into VEDTAK (VEDTAK_ID, SAK_ID, PERSON_ID, AAR, LOPENRSAK, LOPENRVEDTAK, VEDTAKSTATUSKODE,
                    VEDTAKTYPEKODE, UTFALLKODE, RETTIGHETKODE, AKTFASEKODE, FRA_DATO, TIL_DATO,
                    DATO_MOTTATT, AETATENHET_BEHANDLER)
values (3001801, 30018, 30018, 2023, 30018, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
        DATEADD('DAY', -700, CURRENT_DATE), DATEADD('DAY', 30, CURRENT_DATE), DATE '2023-01-01', '4402'),
       (3001802, 30018, 30018, 2023, 30018, 2, 'IVERK', 'E', 'JA', 'AAP', 'UA',
        DATEADD('DAY', -100, CURRENT_DATE), NULL, DATE '2023-01-01', '4402');

insert into V_VEDTAK_MAXDATO (VEDTAK_ID, MAX_DATO, MAX_UNNTAK_DATO)
values (3001801, DATEADD('DAY', 30, CURRENT_DATE), DATEADD('DAY', 760, CURRENT_DATE)),
       (3001802, DATEADD('DAY', 30, CURRENT_DATE), DATEADD('DAY', 760, CURRENT_DATE));

-- 30019: ordinær maksdato i vinduet, men vedtaket går forbi vinduet. Repositoryet filtrerer bare på til_dato.
insert into PERSON (PERSON_ID, FODSELSNR, FORNAVN, ETTERNAVN)
values (30019, '00000030019', 'Test', 'Til-dato etter vinduet');

insert into SAK (SAK_ID, SAKSKODE, REG_DATO, REG_USER, MOD_DATO, MOD_USER, TABELLNAVNALIAS,
                 OBJEKT_ID, AAR, LOPENRSAK, SAKSTATUSKODE)
values (30019, 'AA', DATE '2023-01-01', 'TEST', DATE '2023-01-01', 'TEST', 'PERS', 30019, 2023, 30019, 'AKTIV');

insert into VEDTAK (VEDTAK_ID, SAK_ID, PERSON_ID, AAR, LOPENRSAK, LOPENRVEDTAK, VEDTAKSTATUSKODE,
                    VEDTAKTYPEKODE, UTFALLKODE, RETTIGHETKODE, AKTFASEKODE, FRA_DATO, TIL_DATO,
                    DATO_MOTTATT, AETATENHET_BEHANDLER)
values (3001901, 30019, 30019, 2023, 30019, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
        DATEADD('DAY', -700, CURRENT_DATE), DATEADD('DAY', 100, CURRENT_DATE), DATE '2023-01-01', '4402');

insert into V_VEDTAK_MAXDATO (VEDTAK_ID, MAX_DATO, MAX_UNNTAK_DATO)
values (3001901, DATEADD('DAY', 30, CURRENT_DATE), DATEADD('DAY', 760, CURRENT_DATE));
