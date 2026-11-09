package com.conciliayc.api;

import com.conciliayc.api.dto.DetalleConciliacionResponse;
import com.conciliayc.api.dto.PaginaResultadosResponse;
import com.conciliayc.application.DetalleConciliacionLectura;
import com.conciliayc.application.PaginaResultadosLectura;
import com.conciliayc.application.ServicioConsultaConciliacion;
import com.conciliayc.domain.model.TipoResultado;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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
                servicioConsulta,
                "servicioConsulta"
        );

        this.mapper = Objects.requireNonNull(
                mapper,
                "mapper"
        );
    }

    // ======================================================
    // E07.1 - API-02: CONSULTAR METADATOS
    // ======================================================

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

    // ======================================================
    // E07.2 - API-03: CONSULTAR RESULTADOS PAGINADOS
    // ======================================================

    @GetMapping(
            path = "/{id}/resultados",
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public PaginaResultadosResponse consultarResultados(
            @PathVariable("id") long id,
            @RequestParam(value = "estado", required = false)
            String estado,
            @RequestParam(value = "pagina", required = false)
            String pagina,
            @RequestParam(value = "tamanio", required = false)
            String tamanio
    ) {
        if (id <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El identificador debe ser positivo"
            );
        }

        TipoResultado tipo = convertirEstado(estado);

        Integer numeroPagina = convertirEntero(
                pagina,
                "pagina",
                0,
                Integer.MAX_VALUE
        );

        Integer numeroTamanio = convertirEntero(
                tamanio,
                "tamanio",
                1,
                100
        );

        PaginaResultadosLectura paginaLectura;

        try {
            // E06.4 aplica los valores predeterminados 0 y 20
            // cuando pagina o tamanio son null.
            paginaLectura = servicioConsulta.consultarResultados(
                    id,
                    tipo,
                    numeroPagina,
                    numeroTamanio
            );
        }
        catch (NoSuchElementException excepcion) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Conciliacion no encontrada"
            );
        }

        // El mapper no ordena, filtra ni pagina nuevamente.
        return mapper.mapear(paginaLectura);
    }

    private TipoResultado convertirEstado(String estado) {
        if (estado == null) {
            return null;
        }

        try {
            // Conversion estricta y sensible a mayusculas.
            return TipoResultado.valueOf(estado);
        }
        catch (IllegalArgumentException excepcion) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Categoria de conciliacion invalida"
            );
        }
    }

    private Integer convertirEntero(
            String valor,
            String parametro,
            int minimo,
            int maximo
    ) {
        if (valor == null) {
            return null;
        }

        // Rechaza cadenas vacias, signos y caracteres no numericos.
        if (!valor.matches("[0-9]+")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Parametro invalido: " + parametro
            );
        }

        final int numero;

        try {
            numero = Integer.parseInt(valor);
        }
        catch (NumberFormatException excepcion) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Parametro fuera de rango: " + parametro
            );
        }

        if (numero < minimo || numero > maximo) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Parametro fuera de rango: " + parametro
            );
        }

        return numero;
    }
}
