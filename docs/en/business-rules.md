# Business rules — C01-RN-1.0

[Index](../README.md) · [Español](../es/reglas-de-negocio.md)

## Input and errors

Local: 1 MiB per file, 1–1000 data rows per file, strict UTF-8 (optional initial BOM), LF/CRLF, no isolated CR or NUL. Exact header `referencia_envio,fecha_registro,unidades,estado`. Restricted CSV: literal commas, no quote interpretation or multiline records. Final LF does not create an extra row. Public mode accepts only the official UTF-8 files without BOM, LF and final LF.

Row priority: `LONGITUD_LINEA`, `NUMERO_COLUMNAS`, `REFERENCIA_INVALIDA`, `FECHA_INVALIDA`, `UNIDADES_INVALIDAS`, `ESTADO_INVALIDO`, `COHERENCIA_ESTADO_UNIDADES`. Persisted original up to 512 code points, REST excerpt up to 160; oversized original omitted/null per contract and invalid normalized values null. Render as text, never HTML.

## RN-01–RN-15

| Rule | Behavior |
|---|---|
| RN-01 | Two UTF-8 CSVs with exact header and valid global structure; structurally admitted rows with wrong columns are INVALIDO. |
| RN-02 | Reference `ENV-[0-9]{4,8}`; trim and uppercase, nonempty and no other symbols. |
| RN-03 | Real YYYY-MM-DD date after trim, 2000-01-01..2099-12-31, no timezone conversion. |
| RN-04 | Units after trim: unsigned decimal integer without leading zeros except 0, 0..500. |
| RN-05 | State ENTREGADO or PENDIENTE, trim and uppercase; ENTREGADO requires 1..500, PENDIENTE requires 0. |
| RN-06 | Invalid row: length >512 code points, wrong columns or invalid value; retain priority error and original where applicable; exclude from matching. |
| RN-07 | Group valid rows only by reference; if nA>1 or nB>1, every valid row of that key becomes AMBIGUA_A/B. |
| RN-08 | Match only nA=1 and nB=1 by exact canonical reference. |
| RN-09 | Equal date, units and state in a unique pair: COINCIDENTE. |
| RN-10 | One or more differing fields: DISCREPANTE; canonical list fecha_registro,unidades,estado. |
| RN-11 | Unique valid key with no valid counterpart or duplication: SOLO_A/B. |
| RN-12 | Process invalid, ambiguous, paired, missing rows; deterministic key/source/line order; each row participates once. Balance A+B=2×pairs+unilateral results. |
| RN-13 | Atomic persistence: database error rolls back the entire run. |
| RN-14 | Same bytes/rules, new intent: new run with own ID and equivalent business results. Public replay of same intent does not create another. |
| RN-15 | Do not store CSV binary or client path; sanitized name, SHA-256 and bounded rows. |

## Official scenario

[Warehouse A](../../frontend/public/ejemplos/entregas-almacen.csv) (6 rows), [Distribution B](../../frontend/public/ejemplos/entregas-distribucion.csv) (5 rows). The expected counts below were observed during local integration testing; they are not data from a current run.

| Category | Count |
|---|---:|
| COINCIDENTE | 1 |
| DISCREPANTE | 1 |
| SOLO_A | 1 |
| SOLO_B | 1 |
| AMBIGUA_A | 2 |
| AMBIGUA_B | 1 |
| INVALIDO_A | 1 |
| INVALIDO_B | 1 |

Total: 9; 11 = 2×2 + 7. A line 7: `FECHA_INVALIDA`; B line 6: `COHERENCIA_ESTADO_UNIDADES`. See [API](api.md) and [testing](testing.md).
