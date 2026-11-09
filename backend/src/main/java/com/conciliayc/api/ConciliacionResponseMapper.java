package com.conciliayc.api;

import com.conciliayc.api.dto.DetalleConciliacionResponse;
import com.conciliayc.application.DetalleConciliacionLectura;
import com.conciliayc.domain.model.TipoResultado;

import org.springframework.stereotype.Component;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

@Component
public class ConciliacionResponseMapper {

    public DetalleConciliacionResponse mapear(
            DetalleConciliacionLectura detalle
    ) {
        Objects.requireNonNull(detalle, "detalle");

        // E06.3 almacena la fecha en UTC sin offset.
        // Solo se agrega la representacion UTC al DTO HTTP.
        String creadaEnUtc = detalle.creadaEn()
                .atOffset(ZoneOffset.UTC)
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

        Map<String, Long> conteos = new LinkedHashMap<>();

        for (TipoResultado tipo : TipoResultado.values()) {
            Long cantidad = detalle.conteos().get(tipo);

            if (cantidad == null || cantidad < 0) {
                throw new IllegalStateException(
                        "Resumen de conciliacion inconsistente"
                );
            }

            conteos.put(tipo.name(), cantidad);
        }

        return new DetalleConciliacionResponse(
                detalle.id(),
                creadaEnUtc,
                detalle.nombreA(),
                detalle.nombreB(),
                detalle.hashA(),
                detalle.hashB(),
                detalle.versionReglas(),
                detalle.filasA(),
                detalle.filasB(),
                detalle.totalResultados(),
                conteos
        );
    }
}
