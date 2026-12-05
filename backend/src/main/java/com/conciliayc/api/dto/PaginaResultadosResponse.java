package com.conciliayc.api.dto;

import java.util.List;
import java.util.Objects;

public record PaginaResultadosResponse(
        List<ResultadoConciliacionResponse> items,
        int pagina,
        int tamanio,
        long totalElementos,
        int totalPaginas
) {

    public PaginaResultadosResponse {
        Objects.requireNonNull(items, "items");
        items = List.copyOf(items);
    }
}
