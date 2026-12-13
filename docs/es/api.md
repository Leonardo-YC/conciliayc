# Contrato REST — C01-RN-1.0

[Índice](../README.md) · [English](../en/api.md)


## Alcance

Tres operaciones de negocio y dos endpoints auxiliares solo en perfil `public-demo`. La [exportación efectiva de la API local](../openapi/local.json) es el JSON OpenAPI 3.1.0 generado por la API local en ejecución, antes de incorporar las protecciones públicas. La [especificación pública](../openapi/public-demo.json) es documentación estática derivada de la implementación y de la validación local de integración y seguridad, no una nueva exportación de Spring. No activar Swagger público. Los dos documentos OpenAPI pueden importarse en un cliente de API. No se distribuyen colecciones ni entornos Postman privados. Las solicitudes públicas requieren el manejo de sesión y CSRF documentado.

| Método | Ruta | Resultado |
|---|---|---|
| POST | `/api/v1/conciliaciones` | 201, Location, resumen |
| GET | `/api/v1/conciliaciones/{id}` | 200, metadatos y conteos |
| GET | `/api/v1/conciliaciones/{id}/resultados` | 200, página de resultados |
| GET | `/api/v1/demo/session` | 200, cookie de sesión y `{ "csrf": "…" }` |
| GET | `/api/v1/demo/intenciones/{clave}` | 200, `{ "id": "…" }` decimal como texto |

## Entrada y salida

`multipart/form-data`, partes `archivoA` y `archivoB`. Local: máximo 1 MiB por archivo, 1–1000 filas, UTF-8, cabecera exacta `referencia_envio,fecha_registro,unidades,estado`. Errores estructurales rechazan la petición; filas inválidas admitidas estructuralmente se clasifican. No se almacena el CSV binario original. Texto original persistido hasta 512 puntos de código Unicode y fragmento REST hasta 160, conforme al contrato. No representar originales inválidos como datos normalizados válidos.

El ID en los DTO originales es entero Java long positivo (hasta 9223372036854775807); tratar su representación decimal de forma exacta, no convertir indiscriminadamente a Number JS. La respuesta de creación incluye `id`, `versionReglas`, `filasA`, `filasB`, `totalResultados`, `conteos`. Location permite recuperar el ID exacto; no fabricar un identificador. Los detalles incorporan fecha, nombres, hashes y conteos. Las estructuras completas están en las especificaciones OpenAPI. En recuperación pública el ID se devuelve como string decimal.

Resultados: `estado` exacto y sensible a mayúsculas, opcional; `pagina` 0..2147483647 (default 0), `tamanio` 1..100 (default 20). Solo dígitos decimales; página fuera de rango vacía. Filtro sobre el conjunto persistido, no solo sobre la página visible. Clasificaciones: COINCIDENTE, DISCREPANTE, SOLO_A, SOLO_B, AMBIGUA_A, AMBIGUA_B, INVALIDO_A, INVALIDO_B.

## Flujo público

1. GET `/api/v1/demo/session` con `X-C01-Session: 1`. Devuelve JSON `csrf`; si no hay cookie válida emite `__Host-c01-demo` (Secure, HttpOnly, SameSite=Strict, Path=/, 48 h, sin Domain). No almacenar ni divulgar cookie o CSRF.
2. Crear UUID v4 minúsculo como intención antes del envío. POST con cookie, `X-C01-CSRF` devuelto por sesión, `X-C01-Intencion`, `Origin` exacto y las dos partes oficiales. El proxy confiable sobrescribe `X-C01-Proto` y `X-C01-Client-IP` antes de Spring; no son cabeceras de autenticación que el navegador deba inventar.
3. 201 y Location. GET detalle y resultados requieren cookie propietaria y vigencia. Ambos rechazan acceso ajeno con 404 neutro. No hay listado global.
4. Si se desconoce el resultado, conservar intención; GET `/api/v1/demo/intenciones/{clave}` con la cookie. 200 devuelve ID exacto; 404 no acredita ausencia de persistencia. No reenviar automáticamente. La misma intención vigente devuelve 201 con el mismo ID en replay; otra intención explícita puede generar una nueva conciliación con los mismos bytes (RN-14). Un marcador expirado conservado rechaza replay 410.

### CSV admitidos en público

| Rol | Archivo | Bytes | SHA-256 |
|---|---|---:|---|
| A | `entregas-almacen.csv` | 244 | `1A64FB69D64299B4D156BDD3A9197E2B61650C1F40261158F215C2534973F129` |
| B | `entregas-distribucion.csv` | 210 | `B18F7FD2CAB7941D6EF2FD4AA19838CFEDF62F895A9D9D69B511F3EE848E3AC8` |

Servidor valida roles, tamaños, SHA-256 y partes. Límite multipart público 1 KiB por parte y 16 KiB por solicitud. Nombres enviados por cliente no autorizan archivos; los nombres persistidos son los oficiales. No hay fallback a ejecución local pública.

### Cuotas, retención y errores

3/sesión/h, 10/IP/h, 100/global/24h, una creación concurrente, 500 conciliaciones. Cuotas cuentan creaciones, replay vigente no crea otra. Resultados elegibles 24 h desde creación; planificador de retención cada 5 min (demora inicial 60 s); marcador hasta 72 h desde creación, no 72 h adicionales. Sesión 48 h; acceso sujeto a ambas vigencias. Las secuencias IDENTITY pueden presentar saltos. Los límites se aplican en servidor con puerta Oracle y transacción JPA/JDBC.

| HTTP | Código/interpretación |
|---:|---|
| 400 | Solicitud/ID/filtro/paginación inválidos según operación; `DEMO_INTENCION` para UUID inválido |
| 403 | `DEMO_SESION`, `DEMO_CSRF` — rechazo antes de creación |
| 404 | `HTTP_CONCILIACION_NO_ENCONTRADA` — ausencia, ajeno o recuperación no disponible; no desbloquea incertidumbre |
| 410 | `DEMO_EXPIRADA` — intención expirada con marcador |
| 413 / 415 | Límites y codificación/formato del contrato local; intermediario puede rechazar transporte |
| 422 | Estructura local inválida o `DEMO_ARCHIVOS` antes del motor público |
| 429 | `DEMO_CUOTA`, `DEMO_OCUPADA` — rechazo sin nueva creación; rechazo del controlador incluye `Retry-After: 60`; no reintento automático |
| 500 / 503 / pérdida de conexión | Incertidumbre de persistencia cuando ya se envió POST; `DEMO_NO_CONFIRMADA` en público; recuperar antes de nueva acción |

Errores controlados contienen `codigo`, `mensaje`, `fecha`, `traceId`, `detalles`. No asumir que todo error de un intermediario externo utiliza ese esquema. En público los rechazos inequívocos se distinguen por código y contexto; no inferir ausencia de escritura solo del status. El frontend bloquea envíos duplicados y conserva incertidumbre a través de navegación/recarga de la misma pestaña cuando sessionStorage está disponible. No sustituye la idempotencia Oracle ni garantiza recuperación si se pierde cookie/intención.
