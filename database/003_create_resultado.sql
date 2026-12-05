
-- ConciliaYC C01
-- E04.4 - Tabla RESULTADO
-- Especificacion funcional y tecnica V1.0
-- Ejecutar exclusivamente como CONCILIAYC_APP en FREEPDB1.
-- No contiene credenciales.

WHENEVER SQLERROR EXIT FAILURE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
SET SQLBLANKLINES ON

CREATE TABLE RESULTADO (
    ID NUMBER(19)
        GENERATED ALWAYS AS IDENTITY
        CONSTRAINT PK_RESULTADO PRIMARY KEY,

    CONCILIACION_ID NUMBER(19) NOT NULL,
    REGISTRO_A_ID NUMBER(19),
    REGISTRO_B_ID NUMBER(19),

    TIPO VARCHAR2(20 CHAR) NOT NULL,
    CAMPOS_DIF VARCHAR2(100 CHAR),
    MOTIVO VARCHAR2(200 CHAR),

    -- Relaciones
    CONSTRAINT FK_RES_CONC
        FOREIGN KEY (CONCILIACION_ID)
        REFERENCES CONCILIACION(ID),

    CONSTRAINT FK_RES_REG_A
        FOREIGN KEY (REGISTRO_A_ID)
        REFERENCES REGISTRO(ID),

    CONSTRAINT FK_RES_REG_B
        FOREIGN KEY (REGISTRO_B_ID)
        REFERENCES REGISTRO(ID),

    -- Cada registro solo puede utilizarse una vez por lado
    CONSTRAINT UQ_RES_REG_A
        UNIQUE (REGISTRO_A_ID),

    CONSTRAINT UQ_RES_REG_B
        UNIQUE (REGISTRO_B_ID),

    -- Ocho clasificaciones oficiales
    CONSTRAINT CK_RES_TIPO
        CHECK (
            TIPO IN (
                'COINCIDENTE',
                'DISCREPANTE',
                'SOLO_A',
                'SOLO_B',
                'AMBIGUA_A',
                'AMBIGUA_B',
                'INVALIDO_A',
                'INVALIDO_B'
            )
        ),

    -- Referencias obligatorias segun clasificacion
    CONSTRAINT CK_RES_REFERENCIAS
        CHECK (
            (
                TIPO IN ('COINCIDENTE', 'DISCREPANTE')
                AND REGISTRO_A_ID IS NOT NULL
                AND REGISTRO_B_ID IS NOT NULL
            )
            OR
            (
                TIPO IN ('SOLO_A', 'AMBIGUA_A', 'INVALIDO_A')
                AND REGISTRO_A_ID IS NOT NULL
                AND REGISTRO_B_ID IS NULL
            )
            OR
            (
                TIPO IN ('SOLO_B', 'AMBIGUA_B', 'INVALIDO_B')
                AND REGISTRO_A_ID IS NULL
                AND REGISTRO_B_ID IS NOT NULL
            )
        ),

    -- Campos distintos en orden canonico:
    -- fecha_registro, unidades, estado
    CONSTRAINT CK_RES_CAMPOS_DIF
    CHECK (
        (
            TIPO = 'DISCREPANTE'
            AND CAMPOS_DIF IS NOT NULL
            AND CAMPOS_DIF IN (
                'fecha_registro',
                'unidades',
                'estado',
                'fecha_registro,unidades',
                'fecha_registro,estado',
                'unidades,estado',
                'fecha_registro,unidades,estado'
            )
        )
        OR
        (
            TIPO <> 'DISCREPANTE'
            AND CAMPOS_DIF IS NULL
        )
    )
);
