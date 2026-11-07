
# ConciliaYC

**Código:** C01  
**Nombre descriptivo:** Conciliador de entregas operativas  
**Tipo:** Aplicación web Full Stack  
**Estado:** En desarrollo — implementación pendiente.

## Descripción

ConciliaYC es un proyecto de portafolio profesional orientado a la conciliación de reportes de entregas logísticas ficticias.

Su objetivo es comparar dos archivos CSV: un reporte interno (A) y un reporte de un operador logístico (B), aplicando reglas deterministas para identificar coincidencias, discrepancias, registros ausentes, referencias ambiguas y filas inválidas.

## Tecnologías previstas

- Backend: Java 21, Spring Boot 4.1.2 y Spring Framework.
- Frontend: Angular 21.2.x y TypeScript 5.9.x.
- Base de datos: Oracle AI Database Free 26ai.
- Persistencia: Jakarta Persistence, Hibernate y Spring Data JPA.
- API: HTTP, REST, JSON, OpenAPI y Swagger UI.
- Pruebas: JUnit, Mockito, Oracle real y Postman.
- Versionamiento: Git y GitHub.

## Alcance LEAN

La versión inicial contempla:

- Dos pantallas principales.
- Tres endpoints REST.
- Tres tablas principales en Oracle.
- Quince reglas de negocio (C01-RN-1.0).
- Ocho clasificaciones de conciliación.
- Carga y validación de archivos CSV.
- Persistencia transaccional.
- Consulta de resultados con filtros y paginación.
- Reejecución reproducible.

No incluye autenticación, roles, pagos, microservicios, exportación de resultados ni funcionalidades administrativas.

## Estructura del repositorio

- `backend/`: aplicación Java y Spring Boot.
- `frontend/`: aplicación Angular.
- `database/`: scripts SQL y modelo de datos.
- `docs/`: documentación técnica.
- `samples/`: archivos CSV sintéticos.
- `postman/`: colección de pruebas de API.
- `evidence/`: evidencias verificables del proyecto.

## Instalación y ejecución

Pendiente de implementar y validar.

La demostración local reproducible será la opción principal del proyecto.

## Pruebas

Pendientes de implementación y ejecución.

Los resultados se documentarán únicamente cuando existan evidencias verificables.

## Portafolio

Proyecto orientado a demostrar competencias de Software Engineer / Analista Programador y Full Stack Developer.

Todos los datos utilizados serán sintéticos.

## Documentación

La documentación técnica definitiva, las capturas, el video de demostración y el caso de estudio se prepararán cuando la aplicación esté funcional e integrada.
