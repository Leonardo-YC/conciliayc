package com.conciliayc.application;

import com.conciliayc.domain.model.TipoResultado;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public record ResumenConciliacionPersistida(
        long id,
        int filasA,
        int filasB,
        Map<TipoResultado, Long> cantidadesPorTipo
) {

    public ResumenConciliacionPersistida {
        if (id <= 0) {
            throw new IllegalArgumentException(
                    "El identificador debe ser positivo"
            );
        }

        if (filasA < 1 || filasB < 1) {
            throw new IllegalArgumentException(
                    "Cada archivo debe contener al menos una fila"
            );
        }

        Objects.requireNonNull(
                cantidadesPorTipo, "cantidadesPorTipo"
        );

        EnumMap<TipoResultado, Long> copia =
                new EnumMap<>(TipoResultado.class);

        long totalResultados = 0;

        for (TipoResultado tipo : TipoResultado.values()) {
            Long cantidad = cantidadesPorTipo.get(tipo);

            if (cantidad == null || cantidad < 0) {
                throw new IllegalArgumentException(
                        "Cantidad invalida para " + tipo
                );
            }

            copia.put(tipo, cantidad);
            totalResultados += cantidad;
        }

        long parejas =
                copia.get(TipoResultado.COINCIDENTE)
                        + copia.get(TipoResultado.DISCREPANTE);

        if ((long) filasA + filasB != totalResultados + parejas) {
            throw new IllegalArgumentException(
                    "Balance de registros inconsistente"
            );
        }

        cantidadesPorTipo = Collections.unmodifiableMap(copia);
    }

    public long totalResultados() {
        return cantidadesPorTipo.values()
                .stream()
                .mapToLong(Long::longValue)
                .sum();
    }
}
