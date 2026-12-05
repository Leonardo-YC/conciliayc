package com.conciliayc.application;

import com.conciliayc.domain.model.TipoResultado;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public record DetalleConciliacionLectura(
        long id,
        LocalDateTime creadaEn,
        String nombreA,
        String nombreB,
        String hashA,
        String hashB,
        int filasA,
        int filasB,
        String versionReglas,
        long totalResultados,
        Map<TipoResultado, Long> conteos
) {

    public DetalleConciliacionLectura {
        if (id <= 0) {
            throw new IllegalArgumentException(
                    "El ID de conciliacion debe ser positivo"
            );
        }

        Objects.requireNonNull(creadaEn, "creadaEn");
        Objects.requireNonNull(nombreA, "nombreA");
        Objects.requireNonNull(nombreB, "nombreB");
        Objects.requireNonNull(hashA, "hashA");
        Objects.requireNonNull(hashB, "hashB");
        Objects.requireNonNull(versionReglas, "versionReglas");
        Objects.requireNonNull(conteos, "conteos");

        if (filasA < 1 || filasB < 1 || totalResultados < 0) {
            throw new IllegalArgumentException(
                    "Cantidades de conciliacion invalidas"
            );
        }

        EnumMap<TipoResultado, Long> copia =
                new EnumMap<>(TipoResultado.class);

        long suma = 0;

        for (TipoResultado tipo : TipoResultado.values()) {
            Long cantidad = conteos.get(tipo);

            if (cantidad == null || cantidad < 0) {
                throw new IllegalArgumentException(
                        "Conteo invalido para " + tipo
                );
            }

            copia.put(tipo, cantidad);
            suma += cantidad;
        }

        if (suma != totalResultados) {
            throw new IllegalArgumentException(
                    "El total no coincide con los conteos"
            );
        }

        conteos = Collections.unmodifiableMap(copia);
    }
}
