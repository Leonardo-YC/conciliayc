-- ConciliaYC C01
-- E04.2 - Tabla CONCILIACION
-- Especificacion funcional y tecnica V1.0
-- Ejecutar exclusivamente con CONCILIAYC_APP en FREEPDB1.
-- No contiene credenciales.

WHENEVER SQLERROR EXIT FAILURE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
SET SQLBLANKLINES ON

CREATE TABLE CONCILIACION (
    ID NUMBER(19)
        GENERATED ALWAYS AS IDENTITY
        CONSTRAINT PK_CONCILIACION PRIMARY KEY,

    CREADA_EN TIMESTAMP(6) NOT NULL,

    NOMBRE_A VARCHAR2(128 CHAR) NOT NULL,
    NOMBRE_B VARCHAR2(128 CHAR) NOT NULL,

    HASH_A CHAR(64 CHAR) NOT NULL,
    HASH_B CHAR(64 CHAR) NOT NULL,

    FILAS_A NUMBER(4) NOT NULL,
    FILAS_B NUMBER(4) NOT NULL,

    VERSION_REGLAS VARCHAR2(20 CHAR) NOT NULL,

    CONSTRAINT CK_CONC_ID_POS
        CHECK (ID > 0),

    CONSTRAINT CK_CONC_FILAS_A
        CHECK (FILAS_A BETWEEN 1 AND 1000),

    CONSTRAINT CK_CONC_FILAS_B
        CHECK (FILAS_B BETWEEN 1 AND 1000),

    CONSTRAINT CK_CONC_HASH_A
        CHECK (
            REGEXP_LIKE(
                HASH_A,
                '^[0-9A-Fa-f]{64}$',
                'c'
            )
        ),

    CONSTRAINT CK_CONC_HASH_B
        CHECK (
            REGEXP_LIKE(
                HASH_B,
                '^[0-9A-Fa-f]{64}$',
                'c'
            )
        )
);
