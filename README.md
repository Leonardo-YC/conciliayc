# ConciliaYC

<img src="frontend/public/brand/logo.svg" width="112" alt="ConciliaYC logo">

**Operational delivery reconciliation · Full-stack portfolio project**

[![Java 21](https://img.shields.io/badge/Java-21-E76F00)](docs/en/architecture.md) [![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.1.2-6DB33F)](docs/en/architecture.md) [![Angular](https://img.shields.io/badge/Angular-21-DD0031)](docs/en/architecture.md) [![TypeScript](https://img.shields.io/badge/TypeScript-5.9-3178C6)](docs/en/architecture.md) [![Oracle](https://img.shields.io/badge/Oracle-Free-F80000)](docs/en/database.md) [![License: MIT](https://img.shields.io/badge/License-MIT-green)](LICENSE)

[English documentation](docs/en/architecture.md) · [Documentación en español](docs/es/arquitectura.md) · [Documentation index / Índice](docs/README.md)

ConciliaYC compares two logistics delivery CSV reports and produces traceable, persisted results. It removes the need to manually match references and avoids false matches when a reference is duplicated.

> **Status:** V1 validated locally with Angular, Spring Boot, Oracle and local HTTPS. Public repository release and hosted demo pending; no verified deployment URL yet. Synthetic data only.

## Features

- Strict CSV validation and deterministic matching under C01-RN-1.0, including discrepancies, missing entries, duplicates and invalid rows.
- Atomic Oracle persistence; REST queries with server-side filtering and pagination.
- Five responsive views, light/dark toggle (dark by default), and a results dashboard with row-level traceability.
- Real demo using the same official CSV bytes for preview, download and execution. Local mode accepts custom synthetic CSVs; public mode accepts only the official pair.

## Architecture

```mermaid
flowchart LR
    UI[Angular 21 / TypeScript] -->|REST / multipart| API[Spring Boot / Java 21]
    API --> CORE[CSV validation and matching]
    CORE --> JPA[JPA / Hibernate]
    API --> DEMO[DEMO admission / JDBC ledger]
    JPA --> DB[(Oracle Free)]
    DEMO --> DB
```

**Stack:** Java 21 · Spring Boot 4.1.2 · Angular 21 · TypeScript 5.9 · Oracle Free 23.26.3 · JPA/JDBC · Maven · OpenAPI 3.1 · JUnit · Vitest.

## Demo & screenshots

[Warehouse CSV](frontend/public/ejemplos/entregas-almacen.csv) + [Distribution CSV](frontend/public/ejemplos/entregas-distribucion.csv): **11 input rows → 9 results → 8 categories**, verified in the local integrated scenario. Public mode uses signed anonymous sessions, CSRF, result ownership, intent-based idempotency, quotas and retention. Public writes are disabled by default.

Real application screenshots from local validation / Capturas reales de validación local. [Full gallery and provenance / Galería y procedencia](docs/evidence/README.md).



![Home in dark mode / Inicio oscuro](docs/evidence/01-home.png)

![Official demo / DEMO oficial](docs/evidence/03-demo.png)

![Persisted results / Resultados persistidos](docs/evidence/04-results.png)

## Technical documentation

| Topic | English | Español |
|---|---|---|
| Architecture | [Read](docs/en/architecture.md) | [Leer](docs/es/arquitectura.md) |
| Installation | [Read](docs/en/installation.md) | [Leer](docs/es/instalacion.md) |
| Database | [Read](docs/en/database.md) | [Leer](docs/es/base-de-datos.md) |
| API / OpenAPI | [Read](docs/en/api.md) | [Leer](docs/es/api.md) |
| Business rules | [Read](docs/en/business-rules.md) | [Leer](docs/es/reglas-de-negocio.md) |
| Security | [Read](docs/en/security.md) | [Leer](docs/es/seguridad.md) |
| Testing | [Read](docs/en/testing.md) | [Leer](docs/es/pruebas.md) |

## Español

**ConciliaYC** concilia dos reportes CSV de entregas logísticas, detecta coincidencias, discrepancias, ausencias, duplicados e inválidos, y conserva resultados trazables en Oracle. Incluye cinco vistas responsive, dos temas (oscuro inicial), filtros, paginación y una DEMO real con 11 registros, 9 resultados y 8 categorías. La modalidad local admite CSV sintéticos propios; la pública solo los oficiales, con sesiones aisladas, CSRF, propiedad, idempotencia, cuotas y retención. Validado localmente mediante HTTPS; publicación y URL definitiva pendientes. Consulta la tabla anterior para instalación, arquitectura y contrato completo en español.

## Author / Autor

**Leonardo YC** · [LinkedIn](https://www.linkedin.com/in/leonardoyc/)

Individual software engineering portfolio project / Proyecto individual de ingeniería de software.

[MIT License / Licencia MIT](LICENSE) · [Third-party SVG notices / Avisos SVG de terceros](frontend/public/licencias/lucide.txt).
