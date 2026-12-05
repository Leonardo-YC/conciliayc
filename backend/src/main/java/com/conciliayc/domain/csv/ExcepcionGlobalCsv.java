package com.conciliayc.domain.csv;

import java.util.Objects;

public final class ExcepcionGlobalCsv extends IllegalArgumentException {

    public enum Motivo {
        NOMBRE_AUSENTE,
        NOMBRE_INVALIDO,
        EXTENSION_INVALIDA,
        ARCHIVO_VACIO,
        TAMANIO_EXCEDIDO,
        UTF8_INVALIDO,
        TEXTO_VACIO,
        CARACTER_NUL,
        ENCABEZADO_INVALIDO,
        SALTO_LINEA_INVALIDO,
        SIN_FILAS_DATOS,
        EXCESO_FILAS
    }

    private final Motivo motivo;

    public ExcepcionGlobalCsv(Motivo motivo, String mensaje) {
        super(mensaje);
        this.motivo = Objects.requireNonNull(motivo, "motivo");
    }

    public ExcepcionGlobalCsv(
            Motivo motivo,
            String mensaje,
            Throwable causa
    ) {
        super(mensaje, causa);
        this.motivo = Objects.requireNonNull(motivo, "motivo");
    }

    public Motivo motivo() {
        return motivo;
    }
}
