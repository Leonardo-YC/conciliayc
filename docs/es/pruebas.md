# Pruebas y validación local

[Índice](../README.md) · [English](../en/testing.md)


Resultados de desarrollo acumulados al corte 04/12/2026 (Perú). No son una única ejecución transversal ni certificación independiente de producción.

| Evidencia | Resultado |
|---|---|
| Backend, pruebas únicas acumuladas | 79/79 satisfactorias (incluye JUnit temporal final, no distribuido como prueba activa) |
| Pruebas automatizadas de Angular | 68/68 |
| Angular ajustes visuales | 20/20 (no sumar poblaciones repetidas como únicas) |
| Inicialización temprana | 11/11 |
| Builds local y público finales | Satisfactorios, sin advertencias observadas |
| Integración Angular–Spring–Oracle vía HTTPS local | POST 201, GET detalle y resultados 200; escenario 11/9/8 |
| Seguridad HTTP local | 12/12: sesión, CSRF, archivos oficiales, aislamiento, concurrencia, recuperación, paginación, replay, RN-14 y cuota sesión |
| Persistencia SQL | 4 ejecuciones sintéticas, 44 registros, 36 resultados, 4 intenciones, 0 sin propiedad al corte |
| Clasificaciones / inválidos | 32/32 agrupaciones; 8/8 códigos por línea |
| Campaña Oracle | 1 JUnit, 5 casos: atomicidad, cuota IP, global, capacidad, retención 23/25/71/73 h; rollback 5/5, cinco tablas idénticas, 0 fixtures comprometidos |
| Visual | Resultados 8/8, ajustes 8/8, aceptación visual final 10/10; Edge y Brave; anchos 1440, 1366, 1024, 768, 390, 360 y 320 px CSS |
| Identidad gráfica final | 7/7 pruebas Angular focalizadas; build público satisfactorio |
| Evidencia profesional | Seis capturas reales; resultados persistidos de la sesión original |

Los resultados registrados proceden del entorno local de validación. Las evidencias detalladas, reportes, certificados, scripts de validación y datos privados se mantienen fuera de publicación. No se afirma certificación WCAG 2.2 AA, seguridad universal ni SLA. La aceptación pública posterior se registra a continuación. La reconstrucción binaria idéntica desde checkout limpio no se ha ensayado. El balance de datos fue histórico: las ejecuciones están sujetas a retención; no se conserva indefinidamente el ID 1.

## Reproducción de pruebas

En un checkout dedicado a pruebas, ejecutar pruebas unitarias/MockMvc seleccionadas mediante `mvn -o -Dtest=DemoArchivosTest,DemoFiltroTest,DemoPersistenciaTest,DemoConexionTransaccionalTest test` desde backend (caché disponible y datasource de prueba no operativo para estas pruebas). Desde frontend, `npm test -- --watch=false`. La campaña final JUnit temporal fue retirada; el comando no la ejecuta. Las pruebas Oracle requieren un esquema TEST aislado apropiado y guardias específicas; no ejecutar perfiles de integración Oracle contra esquemas ocupados, ni APP ni DEMO. Ejecutar únicamente en un entorno de pruebas aislado apropiado.

Ver [evidencias](../evidence/README.md) y [seguridad](seguridad.md). La validación de la API local registró HTTP 201/422/413. Las pruebas posteriores de integración y seguridad registraron HTTP 201, rechazo de CSV no oficiales y trazabilidad por línea. No se reconstruyen capturas faltantes.

## Aceptación pública posterior

P04-A: 117 pruebas Java y 110 Angular; P04-D: 3 conciliaciones sintéticas de 11 entradas/9 resultados, 32 comprobaciones API previas, cuota de sesión HTTP 429, concurrencia con runtime corregido 429 + Retry-After:60, retención automática de una conciliación envejecida. 61/61 muestras HTTPS (1800 s), 60/61 internas (1770 s), cero OOM/reinicios en muestras. Reservas en [seguridad](seguridad.md). Activación permanente 12/12/2026; ocho comprobaciones HTTP finales. No afirmar que IDs históricos siguen presentes.
