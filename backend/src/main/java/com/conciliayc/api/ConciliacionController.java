package com.conciliayc.api;

import com.conciliayc.api.dto.DetalleConciliacionResponse;
import com.conciliayc.api.dto.PaginaResultadosResponse;
import com.conciliayc.application.DetalleConciliacionLectura;
import com.conciliayc.application.PaginaResultadosLectura;
import com.conciliayc.application.ServicioConsultaConciliacion;
import com.conciliayc.domain.model.TipoResultado;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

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
@Tag(
        name = "Conciliaciones",
        description = "Conciliacion de reportes CSV de entregas operativas."
)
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
    // E07.5.2 - DOCUMENTACION OPENAPI
    // ======================================================

    @Operation(
            operationId = "obtenerConciliacion",
            summary = "Consultar detalle de una conciliacion",
            description = """
                    Recupera los metadatos y el resumen persistido
                    de una conciliacion mediante su identificador.

                    Incluye nombres de archivos, hashes SHA-256,
                    version de reglas, fecha, filas y conteos.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Detalle recuperado correctamente.",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation = DetalleConciliacionResponse.class
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Identificador invalido.",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation =
                                            ConciliacionCargaExceptionHandler.ErrorHttpResponse.class
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Conciliacion no encontrada.",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation =
                                            ConciliacionCargaExceptionHandler.ErrorHttpResponse.class
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "503",
                    description = "Servicio de consulta temporalmente no disponible.",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation =
                                            ConciliacionCargaExceptionHandler.ErrorHttpResponse.class
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Error interno de consulta.",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation =
                                            ConciliacionCargaExceptionHandler.ErrorHttpResponse.class
                            )
                    )
            )
    })
    @GetMapping(
            path = "/{id}",
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public DetalleConciliacionResponse obtenerConciliacion(
            @Parameter(
                    description = "Identificador positivo de la conciliacion.",
                    required = true,
                    schema = @Schema(
                            type = "integer",
                            format = "int64",
                            minimum = "1"
                    )
            )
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
    // E07.5.2 - DOCUMENTACION OPENAPI
    // ======================================================

    @Operation(
            operationId = "consultarResultados",
            summary = "Consultar resultados de una conciliacion",
            description = """
                    Devuelve resultados persistidos con filtro
                    opcional por categoria y paginacion.

                    El estado se interpreta de forma estricta
                    y distingue mayusculas de minusculas.

                    Los valores predeterminados son:
                    pagina=0 y tamanio=20.

                    El tamanio maximo permitido es 100.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Resultados recuperados correctamente.",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation = PaginaResultadosResponse.class
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Identificador, filtro o paginacion invalidos.",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation =
                                            ConciliacionCargaExceptionHandler.ErrorHttpResponse.class
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Conciliacion no encontrada.",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation =
                                            ConciliacionCargaExceptionHandler.ErrorHttpResponse.class
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "503",
                    description = "Servicio de consulta temporalmente no disponible.",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation =
                                            ConciliacionCargaExceptionHandler.ErrorHttpResponse.class
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Error interno de consulta.",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation =
                                            ConciliacionCargaExceptionHandler.ErrorHttpResponse.class
                            )
                    )
            )
    })
    @GetMapping(
            path = "/{id}/resultados",
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public PaginaResultadosResponse consultarResultados(
            @Parameter(
                    description = "Identificador positivo de la conciliacion.",
                    required = true,
                    schema = @Schema(
                            type = "integer",
                            format = "int64",
                            minimum = "1"
                    )
            )
            @PathVariable("id") long id,

            @Parameter(
                    description = "Categoria opcional. Valores exactos y sensibles a mayusculas.",
                    required = false,
                    schema = @Schema(
                            type = "string",
                            allowableValues = {
                                    "COINCIDENTE",
                                    "DISCREPANTE",
                                    "SOLO_A",
                                    "SOLO_B",
                                    "AMBIGUA_A",
                                    "AMBIGUA_B",
                                    "INVALIDO_A",
                                    "INVALIDO_B"
                            }
                    )
            )
            @RequestParam(value = "estado", required = false)
            String estado,

            @Parameter(
                    description = "Indice de pagina desde cero. Solo digitos decimales.",
                    required = false,
                    schema = @Schema(
                            type = "string",
                            pattern = "^[0-9]+$",
                            defaultValue = "0"
                    )
            )
            @RequestParam(value = "pagina", required = false)
            String pagina,

            @Parameter(
                    description = "Cantidad por pagina entre 1 y 100. Solo digitos decimales.",
                    required = false,
                    schema = @Schema(
                            type = "string",
                            pattern = "^[0-9]+$",
                            defaultValue = "20"
                    )
            )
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
