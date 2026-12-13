# Arquitectura

[Índice](../README.md) · [English](../en/architecture.md)

## Capas y responsabilidades

| Capa | Tecnología acreditada localmente | Función |
|---|---|---|
| Frontend | Angular 21.2.26; CLI/Build 21.2.30; TypeScript 5.9.3; CSS nativo | Cinco rutas, vista previa, formularios, estados y resultados; sin motor paralelo |
| Backend | Java 21.0.13; Spring Boot 4.1.2; Maven 3.9.16; Hibernate 7.4.13.Final | API REST, validadores, motor determinista, servicios y transacciones |
| Persistencia | Oracle Free 23.26.3; Jakarta Persistence/JPA y JDBC | Tres tablas de negocio; dos auxiliares DEMO |
| Calidad | JUnit, Mockito, Vitest 4.1.12, HTTP y SQL independiente | Pruebas focalizadas; ver resultados reales en [pruebas](pruebas.md) |
| Integración | Node 24.22.3, npm 11.19.1, OpenAPI 3.1.0 | Builds, contrato y recursos estáticos |

```mermaid
flowchart LR
  UI[Angular] -->|multipart / JSON| API[Spring Boot REST]
  API --> APP[Servicios de aplicación]
  APP --> CORE[Validadores CSV / Motor RN]
  APP --> JPA[JPA / Hibernate]
  API --> GATE[Admisión DEMO / JDBC]
  GATE --> APP
  JPA --> DB[(Oracle)]
  GATE --> DB
```

El servidor es autoridad de validación, clasificación, conteo y persistencia; Angular no clasifica por su cuenta. `FlujoCreacionService` de alcance raíz comparte el control de creación entre Conciliar y Demo, conserva el bloqueo durante navegación y resultado incierto, y permite recuperar mediante GET fiable. No cancelar o reenviar POST por cambio de ruta. La clave de intención distingue una nueva acción de un replay.

## Rutas y modos

| Ruta | Función |
|---|---|
| `/` | Inicio, propuesta de valor y ejemplo identificado como ilustrativo |
| `/conciliar` | Carga de archivos sintéticos propios en local; restringida en público |
| `/demo` | Vista previa/descarga de los dos recursos oficiales y ejecución manual real |
| `/acerca-de` | Arquitectura y alcance profesional |
| `/conciliaciones/:id` | Dashboard, metadatos, filtros, paginación y detalles |

Identidad Enterprise Data Workspace, navbar sticky, footer global con autor y LinkedIn, selector Sun/Moon, claro/oscuro (oscuro inicial, clave `conciliayc.theme`, migración de `system`, inicialización `theme-init.js`). Inicio, Acerca de, vista previa y descarga no requieren API.

| Modalidad | API | Datos |
|---|---|---|
| Local | `http://127.0.0.1:8080/api/v1` | Esquema local propio, CSV sintéticos propios |
| Pública restringida | `/api/v1`, mismo origen HTTPS, sin fallback a localhost | Oracle DEMO independiente, exclusivamente dos CSV oficiales |

Build de producción predeterminado público; build local explícito. En público, el proxy sirve los archivos Angular y dirige API al backend loopback; Oracle no es accesible directamente por visitantes. JPA y JDBC comparten transacción; una puerta Oracle serializa las decisiones de admisión, motor y ledger. El entorno final de publicación debe ser independiente de APP/TEST. El HTTPS local acreditado no acredita un proveedor ni dominio externo.

Ver [instalación](instalacion.md), [modelo de datos](base-de-datos.md), [API](api.md), [reglas](reglas-de-negocio.md) y [seguridad](seguridad.md).

## Arquitectura desplegada (12/12/2026)

El sitio [público](https://conciliayc.duckdns.org/) utiliza Caddy, Angular estático, Spring Boot 4.1.3 con Tomcat 11.0.30 y Hibernate 7.4.18.Final, y Oracle Autonomous 26ai mediante TCPS/mTLS con ACL del servidor. Oracle Free y la tabla anterior describen la validación histórica local, no las versiones desplegadas. El backend permanece en loopback. Consultar [procedencia de build](../deployment-build.md).
