# Base de datos Oracle

[Índice](../README.md) · [English](../en/database.md)

## Preparar un esquema NUEVO y aislado

En un Oracle Free propio, nunca sobre datos existentes. La modalidad local usa tres tablas; la pública usa cinco en `CONCILIAYC_DEMO`. El usuario DEMO debe ser exactamente ese nombre. La instalación validada localmente empleó FREE/FREEPDB1, cuota USERS de 128 MiB y TEMP. 128 MiB es techo de consumo, no reserva ni garantía de capacidad Oracle Free. Usar una instancia de publicación independiente de los entornos APP/TEST existentes.

1. Conectar con SQL*Plus de forma interactiva como administrador autorizado al PDB, no CDB$ROOT. Confirmar `SESSION_USER`, `ISDBA`, `CON_NAME`, `DB_NAME`, `CDB_NAME`, `DB_UNIQUE_NAME`, `SERVER_HOST`. En Free local: `CON_NAME=DB_NAME=FREEPDB1`, `CDB_NAME=FREE`; no confundir ambos nombres. Verificar USERS/TEMP, capacidad efectiva, ausencia del usuario objetivo y disponer de permisos para la instalación.
2. Crear el usuario nuevo con `NO AUTHENTICATION`, establecer contraseña mediante `PASSWORD` interactivo. Conceder `CREATE SESSION` para la ejecución y temporalmente `CREATE TABLE` y **CREATE SEQUENCE** (necesario para IDENTITY). Ejemplo para DEMO de un Oracle Free nuevo, solo después de confirmar las guardias anteriores:

```sql
CREATE USER CONCILIAYC_DEMO NO AUTHENTICATION
  DEFAULT TABLESPACE USERS TEMPORARY TABLESPACE TEMP QUOTA 128M ON USERS;
GRANT CREATE SESSION, CREATE TABLE, CREATE SEQUENCE TO CONCILIAYC_DEMO;
PASSWORD CONCILIAYC_DEMO
```

Para modalidad local, la instalación equivalente se realiza sobre un usuario local nuevo (por ejemplo CONCILIAYC_APP en un equipo nuevo) y con sus credenciales exclusivas. No otorgar roles amplios, privilegios ANY ni grants sobre otros esquemas. No reutilizar un usuario existente; detenerse si hay objetos o datos. Conectar directamente al usuario recién creado. Confirmar identidad y esquema coincidentes, PDB, instancia, servidor, PROXY_USER nulo, y ausencia de objetos antes del DDL.

```sql
SELECT SYS_CONTEXT('USERENV','SESSION_USER') U,
 SYS_CONTEXT('USERENV','CURRENT_SCHEMA') S,
 SYS_CONTEXT('USERENV','CON_NAME') P,
 SYS_CONTEXT('USERENV','DB_UNIQUE_NAME') D,
 SYS_CONTEXT('USERENV','SERVER_HOST') H,
 SYS_CONTEXT('USERENV','PROXY_USER') X FROM DUAL;
SELECT OBJECT_NAME, OBJECT_TYPE FROM USER_OBJECTS;
```

3. Aplicar en orden los DDL base `database/001_create_conciliacion.sql`, `002_create_registro.sql`, `003_create_resultado.sql`, `004_create_indices.sql`. Son definiciones sin nombres de propietario; sus comentarios históricos mencionan APP. Para DEMO, el DDL base se aplica exclusivamente conectado al nuevo propietario DEMO, siguiendo la secuencia de instalación validada localmente. No se requieren parches históricos ni SQL de diagnóstico adicionales: el esquema base ya incorpora la restricción corregida. Ejecutar con SQL*Plus `WHENEVER SQLERROR EXIT FAILURE ROLLBACK` y `WHENEVER OSERROR EXIT FAILURE ROLLBACK`. Ante error, detenerse; Oracle DDL tiene commits implícitos, no reintentar todo ni eliminar objetos para acomodarlo.
4. Solo DEMO: ejecutar `database/demo/001_protecciones_demo.sql` tras confirmar las tres tablas vacías y destino directo DEMO. Incluye fila inicial de `C01_DEMO_GATE` (ID 1, marca C01_DEMO_V1) y `C01_DEMO_INTENCION`. No repetir en un esquema instalado.
5. Verificar tablas, tres IDENTITY ALWAYS, 47 restricciones ENABLED/VALIDATED y ocho índices VALID/VISIBLE de las tres tablas base; DEMO añade dos tablas y sus restricciones/índices. Confirmar puerta inicial y cero conciliaciones, registros, resultados e intenciones en un destino nuevo. Reconectar como administrador al mismo PDB y retirar ambos privilegios temporales:

```sql
REVOKE CREATE TABLE, CREATE SEQUENCE FROM CONCILIAYC_DEMO;
```

Para local, retirar los mismos privilegios temporales al usuario local recién instalado. Verificar como usuario de runtime `USER_TABLES`, `SESSION_PRIVS`, `USER_ROLE_PRIVS`, `USER_TS_QUOTAS`; como administrador verificar grants directos (ninguno adicional). Para DEMO: CREATE SESSION solamente, cero roles, cuota 128 MiB, cinco tablas. Los derechos del propietario sobre sus propias tablas permanecen. No acceder a APP/TEST ajenos.


### Ejecución de DDL desde SQL*Plus

Desde la raíz del checkout nuevo, conectado al propietario nuevo verificado (no SYS), después de las guardias anteriores:

```sql
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
@database/001_create_conciliacion.sql
@database/002_create_registro.sql
@database/003_create_resultado.sql
@database/004_create_indices.sql
```

Solo para DEMO, confirmar las tres tablas vacías y ejecutar `@database/demo/001_protecciones_demo.sql`. No ejecutar DDL como SYS ni repetir instalación parcialmente aplicada. Revisar `USER_CONSTRAINTS`, `USER_INDEXES` y `USER_TAB_IDENTITY_COLS`; confirmar la puerta `SELECT ID, MARCA FROM C01_DEMO_GATE;` y los conteos de las cuatro tablas de datos. Retirar los privilegios temporales como administrador del mismo PDB, reconectar como propietario y comprobar de nuevo los privilegios.

## Modelo relacional

| Tabla | Responsabilidad |
|---|---|
| CONCILIACION | ID, fecha, nombres/hashes A/B, conteos de entrada, versión de reglas |
| REGISTRO | FK conciliación, fuente, línea física, original limitado, campos válidos o código de error |
| RESULTADO | FK conciliación y registros A/B, clasificación, campos distintos, motivo |
| C01_DEMO_GATE | Fila única ID=1, marca C01_DEMO_V1; bloqueo transaccional |
| C01_DEMO_INTENCION | Clave compuesta sesión hash/intención, hash IP, fecha, FK nullable y única a conciliación |

Las tres tablas base tienen 27 columnas (9/11/7), 47 restricciones y ocho índices en el catálogo de base de datos validado; no hay borrado en cascada. Los índices `IDX_REG_CONC_FUENTE_REF` y `IDX_RES_CONC_TIPO_ID` apoyan agrupación/consulta. Los índices auxiliares por IP/fecha y fecha apoyan cuota y retención. Las IDENTITY son ALWAYS; el rollback puede consumir IDs, no reiniciar secuencias. El ledger JDBC y la persistencia JPA comparten transacción; la retención desvincula el ledger y borra RESULTADO → REGISTRO → CONCILIACION, conserva el marcador hasta 72 h desde creación. Ver [seguridad](seguridad.md).

Fuentes: [DDL base](../../database/001_create_conciliacion.sql), [registros](../../database/002_create_registro.sql), [resultados](../../database/003_create_resultado.sql), [índices](../../database/004_create_indices.sql), [protecciones DEMO](../../database/demo/001_protecciones_demo.sql).

## Oracle Autonomous (despliegue aceptado)

La guía anterior corresponde a Oracle Free local. En el entorno público se instaló un esquema exclusivo DEMO en Autonomous 26ai, tablespace DATA, TEMP, cuota 128 MiB, cinco tablas, tres IDENTITY y privilegio efectivo CREATE SESSION sin roles. TCPS/mTLS mediante JKS, ACL del servidor y guardias de identidad lógica. No ejecutar instrucciones SYSDBA/USERS de Oracle Free contra Autonomous; no reutilizar ni alterar APP/TEST. Los procedimientos administrativos privados no se distribuyen.
