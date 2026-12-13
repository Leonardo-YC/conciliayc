# Oracle database

[Index](../README.md) · [Español](../es/base-de-datos.md)

## Prepare a NEW isolated schema

Use your own Oracle Free installation, never existing data. Local mode uses three tables; public mode uses five in `CONCILIAYC_DEMO` (exact username). The validated local installation used FREE/FREEPDB1, USERS quota of 128 MiB and TEMP. This quota is a consumption ceiling, not reserved storage or a guarantee of Oracle Free capacity. Use a separate deployment instance, not existing APP/TEST environments.

1. Connect interactively as an authorized administrator to the PDB, not CDB$ROOT. Confirm `SESSION_USER`, `ISDBA`, `CON_NAME`, `DB_NAME`, `CDB_NAME`, `DB_UNIQUE_NAME`, `SERVER_HOST`. In local Free, `CON_NAME=DB_NAME=FREEPDB1`, `CDB_NAME=FREE`; these are different identities. Confirm USERS/TEMP, effective capacity, target user absence and permission to install.
2. Create a new user without authentication, set its password interactively with `PASSWORD`. Grant `CREATE SESSION` for runtime and temporarily grant `CREATE TABLE` and **CREATE SEQUENCE** (needed for IDENTITY). Example for a new DEMO schema, only after the checks above:

```sql
CREATE USER CONCILIAYC_DEMO NO AUTHENTICATION
  DEFAULT TABLESPACE USERS TEMPORARY TABLESPACE TEMP QUOTA 128M ON USERS;
GRANT CREATE SESSION, CREATE TABLE, CREATE SEQUENCE TO CONCILIAYC_DEMO;
PASSWORD CONCILIAYC_DEMO
```

For local mode, use an equivalent newly created dedicated user (e.g. CONCILIAYC_APP on a new installation) and separate credentials. No broad roles, ANY privileges or grants on other schemas. Never reuse an existing user; stop if objects or data already exist. Connect directly as the new owner. Confirm matching user/schema, PDB, instance, host, no proxy user, and no objects:

```sql
SELECT SYS_CONTEXT('USERENV','SESSION_USER') U,
 SYS_CONTEXT('USERENV','CURRENT_SCHEMA') S,
 SYS_CONTEXT('USERENV','CON_NAME') P,
 SYS_CONTEXT('USERENV','DB_UNIQUE_NAME') D,
 SYS_CONTEXT('USERENV','SERVER_HOST') H,
 SYS_CONTEXT('USERENV','PROXY_USER') X FROM DUAL;
SELECT OBJECT_NAME, OBJECT_TYPE FROM USER_OBJECTS;
```

3. From the new checkout root in SQL*Plus, as the verified new owner (not SYS), execute in order:

```sql
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
@database/001_create_conciliacion.sql
@database/002_create_registro.sql
@database/003_create_resultado.sql
@database/004_create_indices.sql
```

The base DDL has no explicit owner names; historical comments refer to APP. For DEMO run it only as the new DEMO owner, following the installation sequence validated locally. No additional historical patch or diagnostic SQL is needed: the base schema already includes the corrected constraint. Oracle DDL commits implicitly. Stop on any error; do not rerun the whole installation or drop objects to accommodate a retry.
4. DEMO only: confirm that all three base tables are empty and the connection is directly to DEMO, then run `@database/demo/001_protecciones_demo.sql`. This adds the gate (ID 1, marker C01_DEMO_V1) and the intent ledger. Never rerun on an installed schema.
5. Check `USER_TABLES`, `USER_CONSTRAINTS`, `USER_INDEXES`, `USER_TAB_IDENTITY_COLS`: three ALWAYS identities, 47 ENABLED/VALIDATED constraints and eight VALID/VISIBLE indexes on the base tables, plus auxiliary objects for DEMO. Confirm `SELECT ID, MARCA FROM C01_DEMO_GATE;` and zero rows in reconciliation, records, results and intents for a new DEMO. Reconnect as administrator to the same PDB and revoke both temporary privileges:

```sql
REVOKE CREATE TABLE, CREATE SEQUENCE FROM CONCILIAYC_DEMO;
```

For local mode revoke the same privileges from the newly installed local owner. Reconnect as runtime user and inspect `USER_TABLES`, `SESSION_PRIVS`, `USER_ROLE_PRIVS`, `USER_TS_QUOTAS`; as administrator check direct grants (no additional grants). DEMO: only CREATE SESSION, zero roles, 128 MiB quota, five tables. Inherent ownership rights remain. Do not access unrelated APP/TEST schemas.

## Relational model

| Table | Responsibility |
|---|---|
| CONCILIACION | ID, creation time, A/B names/hashes, input counts, rule version |
| REGISTRO | Reconciliation FK, source, physical line, bounded original, valid values or error code |
| RESULTADO | Reconciliation and A/B record FKs, category, differing fields, reason |
| C01_DEMO_GATE | Single row ID=1, marker C01_DEMO_V1, transactional lock |
| C01_DEMO_INTENCION | Composite session hash/intent key, IP hash, creation time, nullable unique reconciliation FK |

The base tables have 27 columns (9/11/7), 47 constraints and eight indexes in the validated database catalog; no cascading deletes. `IDX_REG_CONC_FUENTE_REF` and `IDX_RES_CONC_TIPO_ID` support grouping/querying. Auxiliary IP/time and time indexes support quotas and retention. ALWAYS identity sequences can advance on rollback; never reset them. The JDBC ledger and JPA persistence share a transaction. Retention unlinks the ledger and deletes RESULTADO → REGISTRO → CONCILIACION, retaining the marker until 72 h after creation. See [security](security.md).

Sources: [base DDL](../../database/001_create_conciliacion.sql), [records](../../database/002_create_registro.sql), [results](../../database/003_create_resultado.sql), [indexes](../../database/004_create_indices.sql), [DEMO protections](../../database/demo/001_protecciones_demo.sql).

## Oracle Autonomous (accepted deployment)

The preceding guide is for local Oracle Free. The hosted environment uses an independent DEMO schema on Autonomous 26ai, DATA/TEMP, 128 MiB quota, five tables, three IDENTITY columns, effective CREATE SESSION only and no roles. TCPS/mTLS through JKS, server ACL and logical identity guards. Do not execute Oracle Free SYSDBA/USERS instructions against Autonomous or alter APP/TEST. Private administrative procedures are not distributed.
