
-- ConciliaYC C01
-- E04.3 - Tabla REGISTRO
-- Especificacion V1.0
-- Decisiones D-E04-01, D-E04-02 y D-E04-03
-- Ejecutar como CONCILIAYC_APP en FREEPDB1.
-- No contiene credenciales.

WHENEVER SQLERROR EXIT FAILURE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
SET SQLBLANKLINES ON

CREATE TABLE REGISTRO (
    ID NUMBER(19)
        GENERATED ALWAYS AS IDENTITY
        CONSTRAINT PK_REGISTRO PRIMARY KEY,

    CONCILIACION_ID NUMBER(19) NOT NULL,
    FUENTE CHAR(1) NOT NULL,
    NUMERO_LINEA NUMBER(4) NOT NULL,

    TEXTO_ORIGINAL VARCHAR2(512 CHAR),
    REFERENCIA_ENVIO VARCHAR2(12 CHAR),
    FECHA_REGISTRO DATE,
    UNIDADES NUMBER(3),
    ESTADO VARCHAR2(12 CHAR),

    VALIDO CHAR(1) NOT NULL,
    ERROR_CODIGO VARCHAR2(40 CHAR),

    CONSTRAINT FK_REG_CONCILIACION
        FOREIGN KEY (CONCILIACION_ID)
        REFERENCES CONCILIACION(ID),

    CONSTRAINT UQ_REG_CONC_FUENTE_LINEA
        UNIQUE (CONCILIACION_ID, FUENTE, NUMERO_LINEA),

    CONSTRAINT CK_REG_FUENTE
        CHECK (FUENTE IN ('A', 'B')),

    CONSTRAINT CK_REG_LINEA
        CHECK (NUMERO_LINEA >= 2),

    CONSTRAINT CK_REG_REFERENCIA
        CHECK (
            REFERENCIA_ENVIO IS NULL
            OR REGEXP_LIKE(
                REFERENCIA_ENVIO,
                '^ENV-[0-9]{4,8}$',
                'c'
            )
        ),

    CONSTRAINT CK_REG_FECHA_DIA
        CHECK (
            FECHA_REGISTRO IS NULL
            OR (
                FECHA_REGISTRO = TRUNC(FECHA_REGISTRO)
                AND FECHA_REGISTRO >= DATE '2000-01-01'
                AND FECHA_REGISTRO < DATE '2100-01-01'
            )
        ),

    CONSTRAINT CK_REG_UNIDADES
        CHECK (
            UNIDADES IS NULL
            OR UNIDADES BETWEEN 0 AND 500
        ),

    CONSTRAINT CK_REG_ESTADO
        CHECK (
            ESTADO IS NULL
            OR ESTADO IN ('ENTREGADO', 'PENDIENTE')
        ),

    CONSTRAINT CK_REG_VALIDO
        CHECK (VALIDO IN ('S', 'N')),

    CONSTRAINT CK_REG_ERROR_CATALOGO
        CHECK (
            ERROR_CODIGO IS NULL
            OR ERROR_CODIGO IN (
                'LONGITUD_LINEA',
                'NUMERO_COLUMNAS',
                'REFERENCIA_INVALIDA',
                'FECHA_INVALIDA',
                'UNIDADES_INVALIDAS',
                'ESTADO_INVALIDO',
                'COHERENCIA_ESTADO_UNIDADES'
            )
        ),

    CONSTRAINT CK_REG_VALIDO_ERROR
        CHECK (
            (VALIDO = 'S' AND ERROR_CODIGO IS NULL)
            OR
            (VALIDO = 'N' AND ERROR_CODIGO IS NOT NULL)
        ),

    CONSTRAINT CK_REG_VALORES
        CHECK (
            (
                VALIDO = 'S'
                AND TEXTO_ORIGINAL IS NOT NULL
                AND REFERENCIA_ENVIO IS NOT NULL
                AND FECHA_REGISTRO IS NOT NULL
                AND UNIDADES IS NOT NULL
                AND ESTADO IS NOT NULL
            )
            OR
            (
                VALIDO = 'N'
                AND REFERENCIA_ENVIO IS NULL
                AND FECHA_REGISTRO IS NULL
                AND UNIDADES IS NULL
                AND ESTADO IS NULL
            )
        ),

    CONSTRAINT CK_REG_COHERENCIA
        CHECK (
            VALIDO = 'N'
            OR (
                ESTADO = 'ENTREGADO'
                AND UNIDADES BETWEEN 1 AND 500
            )
            OR (
                ESTADO = 'PENDIENTE'
                AND UNIDADES = 0
            )
        ),

    CONSTRAINT CK_REG_TEXTO_EXCEPCION
        CHECK (
            TEXTO_ORIGINAL IS NOT NULL
            OR (
                VALIDO = 'N'
                AND ERROR_CODIGO IN (
                    'LONGITUD_LINEA',
                    'NUMERO_COLUMNAS'
                )
            )
        )
);
