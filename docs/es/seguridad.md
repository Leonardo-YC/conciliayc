# Seguridad y publicación

[Índice](../README.md) · [English](../en/security.md)

## Protecciones de producto

- Perfil exclusivo `public-demo`; inicio falla cerrado si no coincide usuario/esquema DEMO, PDB, DB unique name, servidor/servicio según modalidad o puerta. No hay fallback a APP/TEST. El backend escucha en loopback, Oracle restringido mediante ACL/mTLS, DDL y SQL init deshabilitados.
- Sesión anónima con aleatoriedad de 256 bits, HMAC-SHA-256, cookie `__Host-c01-demo`, Secure, HttpOnly, SameSite=Strict, sin Domain y Path=/, 48 h. El token CSRF se liga a la sesión y al origen HTTPS exacto. No exponer secretos ni cookies.
- El proxy sobrescribe las cabeceras de origen de transporte e IP (`X-C01-Proto`, `X-C01-Client-IP`); backend verifica loopback. IP y propietario se registran como HMAC, no valores directos. Rechazar archivos por roles, tamaño, SHA-256 y partes antes del motor. No confiar en UI oculta.
- Ambos GET y recuperación exigen pertenencia y vigencia, con 404 neutro para acceso ajeno. La misma intención vigente recupera el mismo ID; nueva intención RN-14 permite otra ejecución. Sin listado global. Nunca reenviar un POST incierto automáticamente.
- Semáforo temprano y puerta Oracle NOWAIT limitan una creación concurrente. El motor JPA y ledger JDBC comparten transacción; rollback integral. Cuotas: 3/sesión/h, 10/IP/h, 100/global/24 h, 500 conciliaciones almacenadas. Marcador hasta 72 h desde creación, resultados 24 h, retención cada 5 min (inicio 60 s), sesión 48 h. Los datos pueden ser inaccesibles antes de la purga física; retención solo sobre IDs del ledger. Si falla la retención, no admitir creaciones. `DEMO_WRITES_ENABLED=false` por defecto también deshabilita retención y establecimiento de nueva sesión DEMO.
- No caché de API, errores controlados sin secretos, documentación pública dinámica deshabilitada, sin logs de payloads ni bind SQL. No afirmar protección universal contra abuso o certificación de seguridad.

## Checklist previo a publicar

| Control | Estado |
|---|---|
| Admisión, sesión, CSRF, propiedad, concurrencia, replay y recuperación | Acreditados mediante 12 controles HTTPS local |
| Atomicidad, cuotas, capacidad, retención y marcadores | Acreditados mediante cinco casos transaccionales con rollback |
| Esquema DEMO independiente, privilegio mínimo de instalación retirado | Acreditado localmente |
| Secretos en archivos, binarios, artefactos y todo el historial Git | Sanitización y publicación históricas aceptadas; revisar cambios futuros |
| HTTPS real, proxy confiable, Oracle restringido mediante ACL/mTLS, límites de entrada, origen exacto y secretos externos | Aceptado en P04 con reservas |
| Compatibilidad y coste de infraestructura S/0 | Aceptado en P04 con reservas |

Excluir credenciales Oracle, HMAC, archivos `.env` reales, certificados/claves, reportes Surefire/Failsafe (pueden contener propiedades sensibles), configuraciones `.vscode`, entornos Postman, datos privados, auxiliares/fixtures temporales, fuentes de validación no utilizadas, registros privados y dependencias/builds generados. Conservar únicamente plantilla sanitizada, fuentes y documentación revisadas, y capturas reales sanitizadas y revisadas para publicación en `docs/evidence/`. Revisar colecciones y archivos históricos antes de decidir su publicación. `.gitignore` no elimina datos ya rastreados ni historial: detener push ante hallazgos, rotar secretos si procede y resolver el historial afectado antes de publicar. No imprimir valores privados en informes.

No habilitar escritura pública hasta comprobar todas las condiciones del entorno autorizado; no confundir pruebas locales con infraestructura pública. No usar datos reales de clientes. Ver [API](api.md), [instalación](instalacion.md) y [pruebas](pruebas.md).

## Aceptación pública y reservas

Aceptación del 12/12/2026, no garantía universal. R4: 61/61 muestras HTTPS y 60/61 internas (1770 s); retención de conciliación acreditada por scheduler, purga física de intención a 72 h no ensayada; no saturación real IP/global ni carga prolongada. Cuota de sesión probada con runtime anterior; `Retry-After: 60` del corregido probado por concurrencia. npm: toolchain de desarrollo, build aislado, solo estáticos en OCI. JOSE: configuración cerrada, CA externa, sin CA interna/servidor ACME, entradas JWT/JWE/JWK de usuario, TLS bajo demanda ni API admin. SELinux Enforcing no certifica confinamiento de procesos. Renovación TLS y recuperación tras nuevo arranque no ensayadas. Costes estimados S/0 al 12/12 UTC, no garantía futura. Mantener revisiones focalizadas.
