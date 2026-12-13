# Architecture

[Index](../README.md) · [Español](../es/arquitectura.md)

## Layers and responsibilities

| Layer | Historical locally validated technology | Responsibility |
|---|---|---|
| Frontend | Angular 21.2.26; CLI/Build 21.2.30; TypeScript 5.9.3; native CSS | Five routes, preview, forms, states and results; no parallel engine |
| Backend | Java 21.0.13; Spring Boot 4.1.2; Maven 3.9.16; Hibernate 7.4.13.Final | REST API, validators, deterministic engine, services and transactions |
| Persistence | Oracle Free 23.26.3; Jakarta Persistence/JPA and JDBC | Three business tables; two DEMO auxiliary tables |
| Quality | JUnit, Mockito, Vitest 4.1.12, HTTP and independent SQL | Focused tests; see actual outcomes in [testing](testing.md) |
| Integration | Node 24.22.3, npm 11.19.1, OpenAPI 3.1.0 | Builds, contract and static resources |

```mermaid
flowchart LR
  UI[Angular] -->|multipart / JSON| API[Spring Boot REST]
  API --> APP[Application services]
  APP --> CORE[CSV validators / RN engine]
  APP --> JPA[JPA / Hibernate]
  API --> GATE[DEMO admission / JDBC]
  GATE --> APP
  JPA --> DB[(Oracle)]
  GATE --> DB
```

The server is authoritative for validation, classification, counts and persistence; Angular does not classify independently. Root-scoped `FlujoCreacionService` shares creation control between Conciliar and Demo, retaining the lock across navigation and uncertain outcomes and allowing recovery through a reliable GET. Do not cancel or resend POST because of route changes. An intent key distinguishes a new action from replay.

## Routes and modes

| Route | Function |
|---|---|
| `/` | Home, value proposition and explicitly illustrative example |
| `/conciliar` | Custom synthetic CSV upload in local mode; restricted in public mode |
| `/demo` | Preview/download both official resources and manual real execution |
| `/acerca-de` | Architecture and professional scope |
| `/conciliaciones/:id` | Dashboard, metadata, filters, pagination and details |

Enterprise Data Workspace identity, sticky navbar, global author/LinkedIn footer, Sun/Moon toggle, light/dark (dark initially, `conciliayc.theme`, migration of `system`, early `theme-init.js`). Home, About, preview and download do not require the API.

| Mode | API | Data |
|---|---|---|
| Local | `http://127.0.0.1:8080/api/v1` | Dedicated local schema, custom synthetic CSVs |
| Restricted public | `/api/v1`, same-origin HTTPS, no localhost fallback | Independent Oracle DEMO, official CSV pair only |

Default production build is public; local production build is explicit. In public mode a proxy serves Angular files and routes the API to the loopback backend; Oracle is not directly accessible to visitors. JPA and JDBC share a transaction; an Oracle gate serializes admission, engine and ledger decisions. Final deployment must be independent of APP/TEST. Validated local HTTPS does not establish an external provider or domain.

See [installation](installation.md), [database](database.md), [API](api.md), [rules](business-rules.md) and [security](security.md).

## Deployed architecture (12 December 2026)

The [public site](https://conciliayc.duckdns.org/) uses Caddy, static Angular, Spring Boot 4.1.3 with Tomcat 11.0.30 and Hibernate 7.4.18.Final, and Oracle Autonomous 26ai via TCPS/mTLS with a server-restricted ACL. Oracle Free and the preceding table describe historical local validation, not deployed versions. Backend remains loopback-only. See [build provenance](../deployment-build.md).
