package com.conciliayc.api.dto;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record CrearConciliacionResponse(
        long id,
        String versionReglas,
        int filasA,
        int filasB,
        long totalResultados,
        Map<String, Long> conteos
) {

    public CrearConciliacionResponse {
        Objects.requireNonNull(versionReglas, "versionReglas");
        Objects.requireNonNull(conteos, "conteos");

        conteos = Collections.unmodifiableMap(
                new LinkedHashMap<>(conteos)
        );
    }
}
