package com.conciliayc.application;

import java.util.List;
import java.util.Objects;

public record PaginaResultadosLectura(
        List<ResultadoConciliacionLectura> items,
        int pagina,
        int tamanio,
        long totalElementos,
        int totalPaginas
) {

    public PaginaResultadosLectura {
        Objects.requireNonNull(items, "items");

        if (pagina < 0) {
            throw new IllegalArgumentException(
                    "La pagina no puede ser negativa"
            );
        }

        if (tamanio < 1 || tamanio > 100) {
            throw new IllegalArgumentException(
                    "El tamanio debe estar entre 1 y 100"
            );
        }

        if (totalElementos < 0 || totalPaginas < 0) {
            throw new IllegalArgumentException(
                    "Totales de paginacion invalidos"
            );
        }

        if (items.size() > tamanio) {
            throw new IllegalArgumentException(
                    "La pagina supera el tamanio solicitado"
            );
        }

        long paginasCalculadas =
                totalElementos / tamanio
                        + (totalElementos % tamanio == 0 ? 0 : 1);

        if (paginasCalculadas != totalPaginas) {
            throw new IllegalArgumentException(
                    "Cantidad de paginas inconsistente"
            );
        }

        items = List.copyOf(items);
    }
}
