
-- ConciliaYC C01
-- E04.5 - Indices adicionales
-- Especificacion funcional y tecnica V1.0
-- Apartado 8.4 - Integridad y consultas
--
-- Ejecutar como CONCILIAYC_APP en FREEPDB1.
-- Requiere que existan las tres tablas oficiales.
-- Ejecutar una sola vez tras verificar indices existentes.
-- No modifica columnas ni restricciones.
-- No contiene credenciales.

WHENEVER SQLERROR EXIT FAILURE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
SET SQLBLANKLINES ON

-- Indice para consultas de registros por
-- conciliacion, fuente y referencia canonica.
CREATE INDEX IDX_REG_CONC_FUENTE_REF
ON REGISTRO (
    CONCILIACION_ID,
    FUENTE,
    REFERENCIA_ENVIO
);

-- Indice para filtrar resultados por
-- conciliacion y tipo, incluyendo ID.
CREATE INDEX IDX_RES_CONC_TIPO_ID
ON RESULTADO (
    CONCILIACION_ID,
    TIPO,
    ID
);
