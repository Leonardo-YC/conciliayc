package com.conciliayc.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Objects;

public record ResultadoConciliacionResponse(
        String tipo,
        String referenciaEnvio,
        Integer filaA,
        Integer filaB,
        List<String> camposDiferentes,
        RegistroResponse a,
        RegistroResponse b,
        String motivo
) {

    public ResultadoConciliacionResponse {
        Objects.requireNonNull(tipo, "tipo");

        if (camposDiferentes != null) {
            camposDiferentes = List.copyOf(camposDiferentes);
        }
    }

    public record RegistroResponse(
            int numeroLinea,
            String fechaRegistro,
            Integer unidades,
            String estado,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            String codigoError,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            String textoOriginal
    ) {
    }
}
