package com.conciliayc.api.dto;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record DetalleConciliacionResponse(
        long id,
        String creadaEn,
        String nombreA,
        String nombreB,
        String hashA,
        String hashB,
        String versionReglas,
        int filasA,
        int filasB,
        long totalResultados,
        Map<String, Long> conteos
) {

    public DetalleConciliacionResponse {
        Objects.requireNonNull(creadaEn, "creadaEn");
        Objects.requireNonNull(nombreA, "nombreA");
        Objects.requireNonNull(nombreB, "nombreB");
        Objects.requireNonNull(hashA, "hashA");
        Objects.requireNonNull(hashB, "hashB");
        Objects.requireNonNull(versionReglas, "versionReglas");
        Objects.requireNonNull(conteos, "conteos");

        conteos = Collections.unmodifiableMap(
                new LinkedHashMap<>(conteos)
        );
    }
}
