# Installation and reproducible execution

[Index](../README.md) · [Español](../es/instalacion.md)

> Guide for a new environment and synthetic data only. Do not reinstall an existing working schema. Never use existing APP/TEST as DEMO. Verify versions, licensing and resources before installation; do not upgrade by default.

## 1. Requirements

Java 21 (validated 21.0.13), Maven 3.9.16, Oracle Free 23.26.3 with SQL*Plus, Node 24.22.3/npm 11.19.1, Angular via `frontend/package-lock.json`, Git and modern browser. Examples use Windows PowerShell 5.1 x64; verify equivalents on the Linux deployment platform. Database OPEN, PDB READ WRITE and private listener. Local ports: 1521 Oracle, 8080 backend, 4200 Angular dev server.

```powershell
java -version
mvn -version
node --version
npm --version
sqlplus -v
```

Never print credentials. If Oracle is unavailable, check instance/listener status before changing parameters; ORA-12514 does not imply an incorrect password. Check Windows services without routine restarts. Do not change firewall or LOCAL_LISTENER for this guide.

## 2. Database

Follow [database](database.md) to prepare a new schema, check identity and apply DDL. Do not reinstall a validated environment.

## 3. Dependencies and builds

For local execution, install frontend dependencies from the lockfile in a new checkout when network access is permitted, with lifecycle scripts disabled. In an existing installation reuse compatible dependencies and offline Maven when possible. The local build below is not the historical public build.

```powershell
Set-Location frontend
npm ci --ignore-scripts # New local environment; use the lockfile
npm run build -- --configuration production,local
Set-Location ../backend
mvn -DskipTests package
```

Use `mvn -o -DskipTests package` when the required cache exists. Do not use `oracle-it-manual` or `verify` with Oracle integration enabled against occupied schemas. `package` compiles test sources even with `-DskipTests`; keep temporary validation sources outside the compilation tree. Use a complete repository checkout.

## 4. Local mode

Use a dedicated terminal and confirm no inherited Spring profiles or datasource overrides. `DB_URL`, `DB_USER`, `DB_PASSWORD` are required; default `CORS_ORIGIN` is `http://localhost:4200`. From `backend/`, adjust URL/user to your verified dedicated local schema:

```powershell
$env:DB_URL='jdbc:oracle:thin:@//127.0.0.1:1521/FREEPDB1'
$env:DB_USER='CONCILIAYC_APP'
$pw=Read-Host 'Password for your local schema' -AsSecureString
$env:DB_PASSWORD=(New-Object System.Management.Automation.PSCredential('local',$pw)).GetNetworkCredential().Password
$env:CORS_ORIGIN='http://localhost:4200'
$env:C01_OPENAPI_ENABLED='false'
mvn spring-boot:run
```

Do not combine `public-demo` with other profiles. Confirm local listener and effective configuration before submitting files. In another terminal from `frontend/`, run `npm start` and open `http://localhost:4200/`. Local API accepts custom synthetic CSVs. Swagger/OpenAPI is local only, temporarily enabled with `C01_OPENAPI_ENABLED=true`; inspect `/v3/api-docs` or `/swagger-ui.html`. Do not expose those endpoints.

## 5. Public mode (deployment prerequisites)

The root [environment template](../../.env.example) lists variables; it does not load them. Use process environment or a deployment secret store, never Git. Exclusive profile `public-demo`; exact verified destination values for `DEMO_DB_URL`, `DEMO_DB_USER=CONCILIAYC_DEMO`, `DEMO_DB_PASSWORD`, `DEMO_DB_UNIQUE_NAME`, `DEMO_PDB`, `DEMO_SERVER_HOST` in self-managed mode. For Autonomous select `DEMO_DB_MODE=autonomous`, leave `DEMO_SERVER_HOST` empty, and configure logical identity and JKS settings using `.env.example`. Never publish real values. `DEMO_ORIGIN` must be an HTTPS origin without path, trailing slash, credentials or query. `DEMO_SECRET_HEX` is 64 hex characters (32 random bytes); keep a stable secret outside Git. Rotation invalidates previous sessions. Do not print it. `DEMO_WRITES_ENABLED=false` by default disables creation and retention; leave disabled until the target environment meets the security and integration requirements. Public writes were subsequently accepted for the deployed official synthetic demo; never enable them merely by following this local guide.

Example of generating the secret in memory, without saving or sharing output:

```powershell
$bytes=New-Object byte[] 32
$rng=[System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes); $rng.Dispose()
$env:DEMO_SECRET_HEX=[BitConverter]::ToString($bytes).Replace('-','').ToLowerInvariant()
[Array]::Clear($bytes,0,$bytes.Length)
```

Set `SPRING_PROFILES_ACTIVE=public-demo` in the dedicated backend process. Provide DEMO password using `Read-Host -AsSecureString` and PSCredential as in local mode, assigning `DEMO_DB_PASSWORD` instead. Set destination variables and HTTPS origin from the verified environment, not from unverified examples. Use `mvn -o -DskipTests spring-boot:run` if the plugin/cache exists, or the built application with `java -jar` and the same verified environment. Startup must check exclusive profile, user/schema, PDB, DB unique name, mode-specific host/service, absence of Oracle proxy, gate and absence of unowned reconciliations. Spring binds to 127.0.0.1, `server.forward-headers-strategy=none`, DDL none, SQL init never. Do not inherit datasource overrides. Protect external configuration; disable public API documentation and sensitive logging.

**Historical public build (separate from local mode).** Follow [deployment and build provenance](../deployment-build.md). From `frontend/`, in an isolated checkout using the previously verified npm cache, run the following sequence only when authorized:

```powershell
npm ci --offline --ignore-scripts --include=dev --no-audit --no-fund
npm run build -- --configuration production
node scripts/prepare-public-csp.mjs
```

Stop if any command fails. The CSP postprocessing verifies all 19 historical build files; a different build requires review and its own manifest. A raw `production` build without a successful CSP contrast is not approved for automatic deployment. Serve only the accepted `dist/conciliayc-frontend/browser` (relative API) through a same-origin HTTPS proxy. Required: backend inaccessible directly from Internet and Oracle restricted by ACL/mTLS; overwrite (never trust client values) `X-C01-Proto: https` and `X-C01-Client-IP` with a trusted real IP; request size/time limits; no API caching; route `/api/v1` to backend without SPA fallback; remaining SPA routes to index.html, missing assets return 404. Preserve request Origin and cookies; do not log tokens, cookies, headers or payloads. Never route a public proxy to local profile. Verify origin/certificate and actual isolation before enabling writes.

Do not install test certificates globally. Local HTTPS validation helpers, test certificates, browser profiles and private test evidence are not part of the distributed application. The OCI Always Free deployment was accepted on 12 December 2026; continue reviewing security, resources and costs.

## 6. Scenario and verification

Official CSVs in `frontend/public/ejemplos/`; preserve UTF-8 without BOM, LF and final LF. See hashes in [API](api.md). In DEMO review preview/download before manual execution. POST returns 201 and Location; query results using the same session. Expected 11 rows, 9 results and eight categories. Do not resend if the result is uncertain. Never use real data.

Stop only your own servers and clear sensitive process variables (or close the terminal). Do not stop global services or erase data. Do not reinstall existing schemas or create additional data merely to repeat this guide. Reproducibility from a clean public checkout remains to be verified.

**Accepted build and deployment:** see [provenance](../deployment-build.md). Do not use the local guide to change the live server. CSP postprocessing is required to reproduce the historical public index; build commands do not establish binary equivalence.
