-- Datoene ligger langt i fortid eller fremtid slik at testene er uavhengige av dagens dato
insert into PERSON (PERSON_ID, FODSELSNR, FORNAVN, ETTERNAVN)
values (23001, '00000023001', 'Test', 'Lopende med tildato'),
       (23002, '00000023002', 'Test', 'Lopende uten tildato'),
       (23003, '00000023003', 'Test', 'Utlopt'),
       (23004, '00000023004', 'Test', 'Fremtidig'),
       (23005, '00000023005', 'Test', 'Stanset'),
       (23006, '00000023006', 'Test', 'Uten vedtak');

insert into SAK (SAK_ID, SAKSKODE, REG_DATO, REG_USER, MOD_DATO, MOD_USER, TABELLNAVNALIAS,
                 OBJEKT_ID, AAR, LOPENRSAK, SAKSTATUSKODE)
values (23001, 'AA', DATE '2020-01-01', 'TEST', DATE '2020-01-01', 'TEST', 'PERS', 23001, 2020, 23001, 'AKTIV'),
       (23002, 'AA', DATE '2020-01-01', 'TEST', DATE '2020-01-01', 'TEST', 'PERS', 23002, 2020, 23002, 'AKTIV'),
       (23003, 'AA', DATE '2020-01-01', 'TEST', DATE '2020-01-01', 'TEST', 'PERS', 23003, 2020, 23003, 'AKTIV'),
       (23004, 'AA', DATE '2020-01-01', 'TEST', DATE '2020-01-01', 'TEST', 'PERS', 23004, 2020, 23004, 'AKTIV'),
       (23005, 'AA', DATE '2020-01-01', 'TEST', DATE '2020-01-01', 'TEST', 'PERS', 23005, 2020, 23005, 'AKTIV');

-- Ved stans setter Arena til_dato på det stansede vedtaket, så S-vedtaket trenger ikke sjekkes separat
insert into VEDTAK (VEDTAK_ID, SAK_ID, PERSON_ID, AAR, LOPENRSAK, LOPENRVEDTAK, VEDTAKSTATUSKODE,
                    VEDTAKTYPEKODE, UTFALLKODE, RETTIGHETKODE, AKTFASEKODE, FRA_DATO, TIL_DATO,
                    DATO_MOTTATT, AETATENHET_BEHANDLER)
values (2300101, 23001, 23001, 2020, 23001, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
        DATE '2020-01-01', DATE '2999-12-31', DATE '2020-01-01', '4402'),
       (2300201, 23002, 23002, 2020, 23002, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
        DATE '2020-01-01', null, DATE '2020-01-01', '4402'),
       (2300301, 23003, 23003, 2020, 23003, 1, 'AVSLU', 'O', 'JA', 'AAP', 'UA',
        DATE '2020-01-01', DATE '2021-12-31', DATE '2020-01-01', '4402'),
       (2300401, 23004, 23004, 2020, 23004, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
        DATE '2999-01-01', DATE '2999-12-31', DATE '2020-01-01', '4402'),
       (2300501, 23005, 23005, 2020, 23005, 1, 'IVERK', 'O', 'JA', 'AAP', 'UA',
        DATE '2020-01-01', DATE '2024-06-01', DATE '2020-01-01', '4402'),
       (2300502, 23005, 23005, 2020, 23005, 2, 'IVERK', 'S', 'JA', 'AAP', 'UA',
        DATE '2024-06-01', null, DATE '2024-06-01', '4402');

insert into V_VEDTAK_MAXDATO (VEDTAK_ID, MAX_DATO, MAX_UNNTAK_DATO)
values (2300101, DATE '2999-12-31', null),
       (2300201, DATE '2999-12-31', null),
       (2300301, DATE '2021-12-31', null),
       (2300401, DATE '2999-12-31', null),
       (2300501, DATE '2024-06-01', null),
       (2300502, DATE '2024-06-01', null);
