# Testing and local validation

[Index](../README.md) · [Español](../es/pruebas.md)

Accumulated development results as of 04 December 2026 (Peru). Not one transversal run or independent production certification.

| Evidence | Outcome |
|---|---|
| Unique accumulated backend tests | 79/79 successful (includes final temporary JUnit, not distributed as an active test) |
| Angular automated tests | 68/68 |
| Angular visual adjustments | 20/20 (do not add repeated populations as unique) |
| Early theme initialization | 11/11 |
| Final local and public builds | Successful, no observed warnings |
| Angular–Spring–Oracle integration via local HTTPS | POST 201, detail/results GET 200; scenario 11/9/8 |
| Local HTTP security | 12/12: session, CSRF, official files, isolation, concurrency, recovery, pagination, replay, RN-14 and session quota |
| SQL persistence | 4 synthetic runs, 44 records, 36 results, 4 intents, 0 unowned at cutoff |
| Categories / invalid rows | 32/32 groupings; 8/8 error codes by line |
| Oracle campaign | 1 JUnit, 5 cases: atomicity, IP/global quotas, capacity, retention at 23/25/71/73 h; rollback 5/5, five identical tables, 0 committed fixtures |
| Visual | Results 8/8, adjustments 8/8, final visual acceptance 10/10; Edge and Brave; widths 1440, 1366, 1024, 768, 390, 360, 320 CSS px |
| Final branding | 7/7 focused Angular tests; public build successful |
| Professional evidence | Six real screenshots; persisted results from the original session |

Recorded results are from the local validation environment. Detailed evidence, reports, certificates, validation scripts and private data are excluded from publication. No WCAG 2.2 AA certification, universal security or SLA is claimed. The following section records later public acceptance. A fresh byte-identical clean-checkout rebuild remains unverified. The data balance is historical: runs are subject to retention; ID 1 is not kept indefinitely.

## Reproducing tests

In a dedicated test checkout, run selected unit/MockMvc tests with `mvn -o -Dtest=DemoArchivosTest,DemoFiltroTest,DemoPersistenciaTest,DemoConexionTransaccionalTest test` from backend (required cache and non-operational test datasource for these tests). From frontend, `npm test -- --watch=false`. The temporary final JUnit campaign was removed; the command does not run it. Oracle tests require an appropriate isolated TEST schema and specific safeguards; never run Oracle integration profiles against occupied schemas, APP or DEMO. Run only in an appropriate isolated test environment.

See [evidence](../evidence/README.md) and [security](security.md). Local API validation observed HTTP 201/422/413. Subsequent integration and security testing observed HTTP 201, rejection of nonofficial CSVs and row-level traceability. Missing screenshots are not reconstructed.

## Later public acceptance

P04-A: 117 Java and 110 Angular tests; P04-D: three synthetic reconciliations of 11 inputs/9 results, 32 prior API checks, session quota HTTP 429, corrected runtime concurrency 429 + Retry-After:60, automatic retention of one aged reconciliation. 61/61 HTTPS samples (1800 s), 60/61 internal (1770 s), no OOM/restarts in samples. Reservations in [security](security.md). Permanent activation 12 December 2026; eight final HTTP checks. Historical IDs may no longer exist.
