# ConciliaYC

<img src="frontend/public/brand/logo.svg" width="112" alt="ConciliaYC logo">

**Operational delivery reconciliation · Full-stack portfolio project**

**Conciliación de entregas operativas · Proyecto full stack de portafolio**

[![Java 21](https://img.shields.io/badge/Java-21-E76F00)](docs/en/architecture.md) [![Spring Boot 4.1.3](https://img.shields.io/badge/Spring_Boot-4.1.3-6DB33F)](backend/pom.xml) [![Angular 21](https://img.shields.io/badge/Angular-21-DD0031)](frontend/package.json) [![Oracle](https://img.shields.io/badge/Oracle-Autonomous-F80000)](docs/en/database.md) [![MIT](https://img.shields.io/badge/License-MIT-green)](LICENSE)

**[Live demo / DEMO en vivo](https://conciliayc.duckdns.org/demo)** · [Home / Inicio](https://conciliayc.duckdns.org/) · [Español](#español) · [Technical documentation / Documentación técnica](docs/README.md)

## English

ConciliaYC V1 compares two logistics delivery reports in CSV format and produces deterministic, traceable reconciliation results persisted in Oracle. It reduces manual matching effort and avoids false matches when a delivery reference is duplicated. The public demo has been deployed since 12 December 2026 (Peru time), using real application logic and Oracle persistence, not mock responses.

### What it does

- Validates CSV structure and individual records under contract C01-RN-1.0.
- Classifies matches, discrepancies, missing records, ambiguous references and invalid rows without arbitrary pairing.
- Persists results atomically and provides REST detail queries, server-side filtering and pagination.
- Presents a responsive Angular interface with five views, light/dark themes (dark by default), previews and downloadable samples.
- Protects the public demo with isolated anonymous sessions, CSRF, result ownership, intent-based idempotency, quotas and automatic retention.

### Try the demo

Open the [live demo](https://conciliayc.duckdns.org/demo), preview or download the two official synthetic CSVs, select the demo action and inspect the resulting summary and detail. The server validates the exact approved bytes. The public `/conciliar` view explains local mode; arbitrary uploaded reports are not accepted by the public API. Use a fresh anonymous session if you want to see session isolation. Results are temporary; historic result URLs may expire.

[Warehouse CSV](frontend/public/ejemplos/entregas-almacen.csv) · [Distribution CSV](frontend/public/ejemplos/entregas-distribucion.csv)

### Architecture and stack

```mermaid
flowchart LR
    Browser[Browser] -->|HTTPS| Proxy[Caddy / Angular static files]
    Proxy -->|REST / loopback| API[Java 21 / Spring Boot]
    API --> Engine[Deterministic CSV engine]
    API --> Ledger[JPA / JDBC transaction and DEMO gate]
    Engine --> Ledger
    Ledger -->|TCPS / mTLS| DB[(Oracle Autonomous)]
```

Java 21 · Spring Boot 4.1.3 · Spring Framework 7.0.11 · Tomcat 11.0.30 · Hibernate ORM 7.4.18.Final · Oracle JDBC 23.26.4.0.0 · Angular 21.2.26 · TypeScript 5.9.3 · Oracle Autonomous AI Database 26ai · Caddy 2.11.9-based local build · Oracle Linux / OCI Always Free. Local development can use Oracle Database Free in an isolated schema.

### Run locally

Prerequisites: Java 21, Maven 3.9.16, Node 24.22.3/npm 11.19.1, an authorized Oracle Free installation with a new dedicated schema, and Git. Follow the [database guide](docs/en/database.md) and [installation guide](docs/en/installation.md) first. Do not run initialization on an existing schema or use the hosted DEMO credentials.

From `backend/` in a dedicated PowerShell terminal with no inherited Spring profiles or datasource overrides, adapt the local URL and username to your own verified schema:

```powershell
$env:DB_URL='jdbc:oracle:thin:@//127.0.0.1:1521/FREEPDB1'
$env:DB_USER='CONCILIAYC_APP'
$pw=Read-Host 'Local schema password' -AsSecureString
$env:DB_PASSWORD=(New-Object System.Management.Automation.PSCredential('local',$pw)).GetNetworkCredential().Password
$env:CORS_ORIGIN='http://localhost:4200'
$env:C01_OPENAPI_ENABLED='false'
mvn spring-boot:run
```

In another terminal from `frontend/`:

```powershell
npm ci --ignore-scripts
npm start
```

Open `http://localhost:4200/`; use only synthetic CSVs. Clear sensitive variables or close the dedicated terminal afterwards. The public build uses `npm run build -- --configuration production` and the accepted [CSP postprocessing recipe](docs/deployment-build.md); do not use the local build on a public host. Build inputs are versioned; a new clean-checkout byte-for-byte rebuild of the deployed artifacts has not been performed during final source reconciliation.

### Demo boundaries

This is a portfolio demonstration, not an enterprise service, production SLA or security certification. Public writes are restricted to the official synthetic pair; sessions last 48 hours, results are eligible for deletion after 24 hours and intent markers after 72 hours. Session/IP/global quotas and one concurrent creation are enforced by the backend. Free-tier availability and maintenance may affect access. No real or confidential data should be uploaded. See [security and acceptance notes](docs/en/security.md).

## Español

ConciliaYC V1 compara dos reportes CSV de entregas logísticas y genera resultados deterministas y trazables persistidos en Oracle. Reduce el cruce manual de referencias y evita emparejamientos falsos cuando existen duplicados. La DEMO pública está desplegada desde el 12 de diciembre de 2026 (Perú), con motor y persistencia reales, sin respuestas simuladas.

### Funcionalidades

- Validación de estructura CSV y filas conforme al contrato C01-RN-1.0.
- Clasificación de coincidencias, discrepancias, ausencias, ambigüedades y filas inválidas sin emparejamientos arbitrarios.
- Persistencia atómica y API REST con consultas de detalle, filtros y paginación en servidor.
- Cinco vistas responsive en Angular, temas Claro y Oscuro (predeterminado), vista previa y descarga de muestras.
- DEMO protegida mediante sesiones anónimas aisladas, CSRF, propiedad, idempotencia por intención, cuotas y retención automática.

### Probar la DEMO

Abre la [DEMO en vivo](https://conciliayc.duckdns.org/demo), revisa o descarga los dos CSV sintéticos oficiales, ejecuta la conciliación y consulta el resumen y sus resultados. El servidor comprueba los bytes aprobados. La vista pública `/conciliar` informa sobre la modalidad local; la API pública no admite reportes arbitrarios. Los resultados son temporales y los enlaces históricos pueden expirar.

[CSV almacén](frontend/public/ejemplos/entregas-almacen.csv) · [CSV distribución](frontend/public/ejemplos/entregas-distribucion.csv)

### Arquitectura y tecnologías

Caddy ofrece HTTPS y archivos estáticos Angular en un solo origen, reenvía la API REST al backend Java/Spring Boot en loopback y este utiliza Oracle Autonomous por TCPS/mTLS. Java 21, Spring Boot 4.1.3, Spring Framework 7.0.11, Tomcat 11.0.30, Hibernate 7.4.18.Final, JDBC 23.26.4.0.0, Angular 21.2.26, TypeScript 5.9.3, Oracle Autonomous AI Database 26ai y Caddy basado en 2.11.9 compilado localmente. Oracle Linux en OCI Always Free. En local puede emplearse Oracle Database Free con esquema aislado. Ver [arquitectura](docs/es/arquitectura.md).

### Ejecución local

Requisitos: Java 21, Maven 3.9.16, Node 24.22.3/npm 11.19.1, Oracle Free y un esquema nuevo propio, Git. Sigue primero la [guía de base de datos](docs/es/base-de-datos.md) y la [instalación](docs/es/instalacion.md). Los comandos de la sección inglesa configuran un esquema local propio mediante variables externas, arrancan el backend con `mvn spring-boot:run` y Angular con `npm ci --ignore-scripts` y `npm start`. Abre `http://localhost:4200/`. No uses las credenciales de la DEMO alojada ni reinstales un esquema existente. El build público utiliza `production` y la [receta CSP](docs/deployment-build.md); no se ha repetido una reconstrucción íntegra idéntica de los binarios desplegados durante E13.6.

### Límites de la demostración

Proyecto de portafolio, sin SLA, certificación de seguridad ni garantía de disponibilidad empresarial. Solo se admiten los dos CSV sintéticos oficiales. Sesión de 48 h, resultados elegibles para retención a las 24 h y marcadores de intención hasta las 72 h. Cuotas por sesión/IP/global y una creación concurrente. La disponibilidad puede depender del proveedor gratuito y de su mantenimiento. No usar datos personales, reales o confidenciales. Consulta [seguridad y reservas](docs/es/seguridad.md).

## Example / Ejemplo de conciliación

**6 warehouse rows + 5 distribution rows = 11 inputs → 9 results across 8 categories.**

**6 filas de almacén + 5 de distribución = 11 entradas → 9 resultados en 8 categorías.**

| Classification / Clasificación | Count / Cantidad |
|---|---:|
| COINCIDENTE | 1 |
| DISCREPANTE | 1 |
| SOLO_A | 1 |
| SOLO_B | 1 |
| AMBIGUA_A | 2 |
| AMBIGUA_B | 1 |
| INVALIDO_A — FECHA_INVALIDA | 1 |
| INVALIDO_B — COHERENCIA_ESTADO_UNIDADES | 1 |
| **Total** | **9** |

Actual local screenshots, retained as historical evidence (not live screenshots) / Capturas locales reales, conservadas como evidencia histórica (no capturas en vivo). [Gallery / Galería](docs/evidence/README.md).

![Home / Inicio](docs/evidence/01-home.png)

![Demo / DEMO](docs/evidence/03-demo.png)

![Results / Resultados](docs/evidence/04-results.png)

## Technical documentation / Documentación técnica

| Topic / Tema | English | Español |
|---|---|---|
| Architecture / Arquitectura | [Read](docs/en/architecture.md) | [Leer](docs/es/arquitectura.md) |
| Installation / Instalación | [Read](docs/en/installation.md) | [Leer](docs/es/instalacion.md) |
| Database / Base de datos | [Read](docs/en/database.md) | [Leer](docs/es/base-de-datos.md) |
| API / OpenAPI | [Read](docs/en/api.md) | [Leer](docs/es/api.md) |
| Business rules / Reglas | [Read](docs/en/business-rules.md) | [Leer](docs/es/reglas-de-negocio.md) |
| Security / Seguridad | [Read](docs/en/security.md) | [Leer](docs/es/seguridad.md) |
| Testing / Pruebas | [Read](docs/en/testing.md) | [Leer](docs/es/pruebas.md) |
| Build provenance / Procedencia | [EN / ES](docs/deployment-build.md) | [ES / EN](docs/deployment-build.md) |

## Author / Autor

**Leonardo YC** · [LinkedIn](https://www.linkedin.com/in/leonardoyc/)

Individual software engineering portfolio project / Proyecto individual de ingeniería de software.

[MIT License / Licencia MIT](LICENSE) · [Lucide notices / Avisos Lucide](frontend/public/licencias/lucide.txt) · [Caddy recipe license / Licencia receta Caddy](deployment/caddy/LICENSE).
