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

## OpenAPI y Swagger UI

La API REST de ConciliaYC incorpora documentación mediante **springdoc-openapi 3.2.0**, integrado con Spring Boot y Spring Web MVC.

La documentación permite consultar los contratos HTTP y explorar las operaciones existentes mediante Swagger UI.

### Seguridad y habilitación local

Por seguridad, OpenAPI y Swagger UI están **deshabilitados por defecto**.

Su habilitación se controla mediante la variable de entorno `C01_OPENAPI_ENABLED`, configurada en `backend/src/main/resources/application.properties`:

```properties
springdoc.api-docs.enabled=${C01_OPENAPI_ENABLED:false}
springdoc.swagger-ui.enabled=${C01_OPENAPI_ENABLED:false}
```

Para habilitar temporalmente la documentación en PowerShell 5.1, ejecuta antes de iniciar el backend:

```powershell
$env:C01_OPENAPI_ENABLED = 'true'
```

Esta variable se aplica a la sesión actual de PowerShell y a los procesos iniciados desde ella.

El servidor se mantiene restringido a la interfaz local mediante:

```properties
server.address=127.0.0.1
```

No debe exponerse Swagger UI ni la API públicamente sin una evaluación de seguridad independiente.

### Acceso a la documentación

Una vez iniciado correctamente el backend con la documentación habilitada, estarán disponibles las siguientes direcciones:

**Especificación OpenAPI JSON:**

http://127.0.0.1:8080/v3/api-docs

**Interfaz Swagger UI:**

http://127.0.0.1:8080/swagger-ui.html

Estas direcciones presuponen el puerto predeterminado `8080` y la ausencia de un `context-path` adicional.

El acceso y la generación efectiva de la especificación se verificarán durante la validación de E07.5.2.

### Endpoints REST documentados

La API contempla tres operaciones:

| Método | Endpoint | Descripción |
|---|---|---|
| POST | `/api/v1/conciliaciones` | Crear una conciliación mediante dos archivos CSV |
| GET | `/api/v1/conciliaciones/{id}` | Consultar el detalle de una conciliación |
| GET | `/api/v1/conciliaciones/{id}/resultados` | Consultar resultados filtrados y paginados |

La operación POST utiliza `multipart/form-data` y recibe los archivos `archivoA` y `archivoB`.

La consulta de resultados admite los parámetros opcionales `estado`, `pagina` y `tamanio`.

La documentación describe las estructuras de respuesta y los códigos HTTP correspondientes a los contratos implementados, sin modificar su comportamiento.

### Deshabilitar OpenAPI y Swagger UI

Para deshabilitar explícitamente la documentación desde PowerShell:

```powershell
$env:C01_OPENAPI_ENABLED = 'false'
```

Si el backend ya está ejecutándose, deberá reiniciarse con la nueva configuración para aplicar el cambio.

La documentación permanece deshabilitada cuando la variable no está definida, debido al valor predeterminado `false`.

## Pruebas

Pendientes de implementación y ejecución.

Los resultados se documentarán únicamente cuando existan evidencias verificables.

## Portafolio

Proyecto orientado a demostrar competencias de Software Engineer / Analista Programador y Full Stack Developer.

Todos los datos utilizados serán sintéticos.

## Documentación

La documentación técnica definitiva, las capturas, el video de demostración y el caso de estudio se prepararán cuando la aplicación esté funcional e integrada.