# Security and publication

[Index](../README.md) · [Español](../es/seguridad.md)

## Product protections

- Exclusive `public-demo` profile; fail-closed startup if DEMO user/schema, PDB, DB unique name, mode-specific host/service or gate differ. No APP/TEST fallback. Backend binds to loopback, Oracle Autonomous is access-restricted (ACL and mTLS) and not directly available to visitors, DDL and SQL init disabled.
- Anonymous session with 256-bit randomness, HMAC-SHA-256, `__Host-c01-demo` cookie, Secure, HttpOnly, SameSite=Strict, no Domain and Path=/, 48 h. CSRF token bound to session and exact HTTPS origin. Do not expose secrets or cookies.
- Proxy overwrites transport-origin and IP headers (`X-C01-Proto`, `X-C01-Client-IP`); backend verifies loopback. IP and owner stored as HMAC values, not raw values. Reject files by role, size, SHA-256 and parts before the engine. Do not trust hidden UI.
- Both GETs and recovery require ownership and validity, with neutral 404 for other sessions. Same valid intent recovers the same ID; new RN-14 intent permits another execution. No global listing. Never automatically resend an uncertain POST.
- Early semaphore and Oracle NOWAIT gate allow one concurrent creation. JPA engine and JDBC ledger share a transaction with full rollback. Quotas: 3/session/hour, 10/IP/hour, 100 globally/24 h, 500 stored reconciliations. Marker until 72 h from creation, results 24 h, retention every 5 min (initial delay 60 s), session 48 h. Data can become inaccessible before physical purge; retention affects ledger IDs only. Retention failure blocks creations. `DEMO_WRITES_ENABLED=false` by default also disables retention and establishment of a new DEMO session.
- No API caching, controlled errors without secrets, dynamic public API documentation disabled, no payload or SQL bind logs. No universal abuse protection or security certification is claimed.

## Pre-publication checklist

| Control | Status |
|---|---|
| Admission, session, CSRF, ownership, concurrency, replay and recovery | Accredited by 12 local HTTPS checks |
| Atomicity, quotas, capacity, retention and markers | Accredited by five transactional rollback cases |
| Independent DEMO schema, temporary installation privileges revoked | Locally accredited |
| Secrets in files, binaries, artifacts and full Git history | Historical sanitization and publication accepted; future changes require review |
| Real HTTPS, trusted proxy, ACL/mTLS-restricted Oracle, request limits, exact origin and external secrets | Accepted in P04 with reservations |
| Infrastructure compatibility and S/0 cost | Accepted in P04 with reservations |

Exclude Oracle credentials, HMAC secrets, actual `.env` files, certificates/keys, Surefire/Failsafe reports (may contain sensitive properties), `.vscode` configuration, Postman environments, private data, temporary helpers/fixtures, unused validation sources, private records and generated dependencies/builds. Retain only sanitized template, reviewed sources and documentation, and sanitized real screenshots reviewed for disclosure in `docs/evidence/`. Review historical collections and files before deciding on publication. `.gitignore` does not remove tracked data or history: stop push on findings, rotate secrets as applicable and resolve affected history before publication. Never print private values in reports.

Do not enable public writes until the authorized environment meets all conditions; local tests do not establish public infrastructure. Do not use real customer data. See [API](api.md), [installation](installation.md) and [testing](testing.md).

## Public acceptance and reservations

Accepted 12 December 2026, not a universal guarantee. R4: 61/61 HTTPS samples and 60/61 internal samples (1770 s); reconciliation retention demonstrated by scheduler, physical intent purge at 72 h not exercised; no IP/global saturation or prolonged load test. Session quota tested with earlier runtime; corrected `Retry-After: 60` verified by concurrency. npm: development toolchain, isolated build, static-only OCI. JOSE: restricted configuration, external CA, no internal CA/ACME server, user JWT/JWE/JWK inputs, on-demand TLS or admin API. SELinux Enforcing does not certify process confinement. Future TLS renewal and recovery after a new boot have not been exercised. Estimated cost S/0 through 12 December UTC, no future guarantee. Continue focused review.
