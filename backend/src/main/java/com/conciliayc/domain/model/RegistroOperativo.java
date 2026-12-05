package com.conciliayc.domain.model;

import java.time.LocalDate;
import java.util.Objects;

public record RegistroOperativo(
        Fuente fuente,
        int numeroLinea,
        String textoOriginal,
        String referenciaEnvio,
        LocalDate fechaRegistro,
        Integer unidades,
        EstadoEntrega estado,
        CodigoErrorFila codigoError
) {

    public RegistroOperativo {

        Objects.requireNonNull(fuente, "fuente");

        if (numeroLinea < 2) {
            throw new IllegalArgumentException(
                    "El numero de linea debe ser >= 2"
            );
        }

        // Oracle interpreta la cadena vacia como NULL.
        if (textoOriginal != null && textoOriginal.isEmpty()) {
            textoOriginal = null;
        }

        // No truncar una linea original.
        if (textoOriginal != null
                && textoOriginal.codePointCount(
                        0, textoOriginal.length()) > 512) {
            throw new IllegalArgumentException(
                    "El texto original supera 512 caracteres"
            );
        }

        if (codigoError == null) {

            // Estructura de una fila ya validada.
            if (textoOriginal == null
                    || referenciaEnvio == null
                    || fechaRegistro == null
                    || unidades == null
                    || estado == null) {
                throw new IllegalArgumentException(
                        "Un registro valido requiere valores completos"
                );
            }

        } else {

            // Los valores normalizados de una fila invalida
            // no se conservan en el modelo.
            if (referenciaEnvio != null
                    || fechaRegistro != null
                    || unidades != null
                    || estado != null) {
                throw new IllegalArgumentException(
                        "Un registro invalido no debe tener valores normalizados"
                );
            }

            if (codigoError == CodigoErrorFila.LONGITUD_LINEA
                    && textoOriginal != null) {
                throw new IllegalArgumentException(
                        "Una linea excesiva no conserva texto original"
                );
            }

            // El texto puede ser nulo para una linea vacia
            // o para una linea excesivamente larga.
            if (codigoError != CodigoErrorFila.LONGITUD_LINEA
                    && codigoError != CodigoErrorFila.NUMERO_COLUMNAS
                    && textoOriginal == null) {
                throw new IllegalArgumentException(
                        "El error requiere texto original"
                );
            }
        }
    }

    public static RegistroOperativo crearValido(
            Fuente fuente,
            int numeroLinea,
            String textoOriginal,
            String referenciaEnvio,
            LocalDate fechaRegistro,
            Integer unidades,
            EstadoEntrega estado
    ) {
        return new RegistroOperativo(
                fuente,
                numeroLinea,
                textoOriginal,
                referenciaEnvio,
                fechaRegistro,
                unidades,
                estado,
                null
        );
    }

    public static RegistroOperativo crearInvalido(
            Fuente fuente,
            int numeroLinea,
            String textoOriginal,
            CodigoErrorFila codigoError
    ) {
        Objects.requireNonNull(codigoError, "codigoError");

        return new RegistroOperativo(
                fuente,
                numeroLinea,
                textoOriginal,
                null,
                null,
                null,
                null,
                codigoError
        );
    }

    public boolean valido() {
        return codigoError == null;
    }
}
