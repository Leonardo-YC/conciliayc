package com.conciliayc.api;

import com.conciliayc.api.dto.DetalleConciliacionResponse;
import com.conciliayc.application.DetalleConciliacionLectura;
import com.conciliayc.application.ServicioConsultaConciliacion;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.NoSuchElementException;
import java.util.Objects;

@RestController
@RequestMapping("/api/v1/conciliaciones")
public class ConciliacionController {

    private final ServicioConsultaConciliacion servicioConsulta;
    private final ConciliacionResponseMapper mapper;

    public ConciliacionController(
            ServicioConsultaConciliacion servicioConsulta,
            ConciliacionResponseMapper mapper
    ) {
        this.servicioConsulta = Objects.requireNonNull(
                servicioConsulta, "servicioConsulta"
        );

        this.mapper = Objects.requireNonNull(
                mapper, "mapper"
        );
    }

    @GetMapping(
            path = "/{id}",
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public DetalleConciliacionResponse obtenerConciliacion(
            @PathVariable("id") long id
    ) {
        if (id <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El identificador debe ser positivo"
            );
        }

        DetalleConciliacionLectura detalle;

        try {
            detalle = servicioConsulta.obtenerConciliacion(id);
        }
        catch (NoSuchElementException excepcion) {
            // No propagar mensajes internos del servicio.
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Conciliacion no encontrada"
            );
        }

        return mapper.mapear(detalle);
    }
}
