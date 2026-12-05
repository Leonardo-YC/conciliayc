# Reglas de negocio — C01-RN-1.0

[Índice](../README.md) · [English](../en/business-rules.md)

## Entrada y errores

Local: 1 MiB por archivo, 1–1000 filas por archivo, UTF-8 estricto (BOM inicial opcional), LF/CRLF, sin CR aislado ni NUL. Cabecera exacta `referencia_envio,fecha_registro,unidades,estado`. CSV restringido: comas literales, sin interpretación de comillas ni registros multilínea. LF final no crea fila adicional. El modo público solo admite los dos archivos oficiales UTF-8 sin BOM, LF y LF final.

Prioridad por fila: `LONGITUD_LINEA`, `NUMERO_COLUMNAS`, `REFERENCIA_INVALIDA`, `FECHA_INVALIDA`, `UNIDADES_INVALIDAS`, `ESTADO_INVALIDO`, `COHERENCIA_ESTADO_UNIDADES`. Original persistido hasta 512 puntos de código, fragmento REST hasta 160; original excesivo omitido/nulo según contrato y valores normalizados inválidos nulos. Renderizar como texto, nunca HTML.

## RN-01–RN-15

| Regla | Comportamiento |
|---|---|
| RN-01 | Dos CSV UTF-8, cabecera exacta y estructura global válida; filas admisibles con columnas incorrectas se clasifican INVALIDO. |
| RN-02 | Referencia `ENV-[0-9]{4,8}`; trim y mayúsculas, no vacía ni signos ajenos. |
| RN-03 | Fecha real AAAA-MM-DD tras trim, 2000-01-01..2099-12-31, sin conversión de zona horaria. |
| RN-04 | Unidades tras trim: entero decimal sin signo ni ceros iniciales salvo 0, 0..500. |
| RN-05 | Estado ENTREGADO o PENDIENTE, trim y mayúsculas; ENTREGADO exige 1..500, PENDIENTE exige 0. |
| RN-06 | Fila inválida: longitud >512 puntos de código, columnas o valor incorrectos; conservar error prioritario y original cuando corresponda; excluir del emparejamiento. |
| RN-07 | Agrupar solo filas válidas por referencia; si nA>1 o nB>1, toda fila válida de la clave resulta AMBIGUA_A/B. |
| RN-08 | Emparejar solo nA=1 y nB=1 por referencia canónica exacta. |
| RN-09 | Fecha, unidades y estado iguales en pareja única: COINCIDENTE. |
| RN-10 | Uno o más campos distintos: DISCREPANTE; lista canónica fecha_registro,unidades,estado. |
| RN-11 | Clave válida única sin contraparte válida ni duplicidad: SOLO_A/B. |
| RN-12 | Procesar inválidos, ambiguos, pares, ausentes; orden determinista por clave, fuente y línea; cada registro participa una vez. Balance filas A+B=2×pares+unilaterales. |
| RN-13 | Persistencia atómica: error de BD revierte la ejecución completa. |
| RN-14 | Mismos bytes y reglas, nueva intención: nueva ejecución con ID propio y resultados de negocio equivalentes. Replay de misma intención pública no crea otra. |
| RN-15 | No guardar CSV binario ni ruta cliente; nombre limpio, SHA-256 y filas limitadas. |

## Escenario oficial

[Almacén A](../../frontend/public/ejemplos/entregas-almacen.csv) (6 filas), [Distribución B](../../frontend/public/ejemplos/entregas-distribucion.csv) (5 filas). Los siguientes conteos esperados se observaron durante las pruebas locales de integración; no son datos de una ejecución actual.

| Clasificación | Conteo |
|---|---:|
| COINCIDENTE | 1 |
| DISCREPANTE | 1 |
| SOLO_A | 1 |
| SOLO_B | 1 |
| AMBIGUA_A | 2 |
| AMBIGUA_B | 1 |
| INVALIDO_A | 1 |
| INVALIDO_B | 1 |

Total: 9; 11 = 2×2 + 7. A línea 7: `FECHA_INVALIDA`; B línea 6: `COHERENCIA_ESTADO_UNIDADES`. Ver [API](api.md) y [pruebas](pruebas.md).
