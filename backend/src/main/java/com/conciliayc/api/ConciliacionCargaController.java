package com.conciliayc.api;

import com.conciliayc.api.dto.CrearConciliacionResponse;
import com.conciliayc.application.ResumenConciliacionPersistida;
import com.conciliayc.application.ServicioConciliacion;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.util.Objects;

@org.springframework.context.annotation.Profile("!public-demo")
@RestController
@RequestMapping("/api/v1/conciliaciones")
@Tag(
        name = "Conciliaciones",
        description = "Conciliacion de reportes CSV de entregas operativas."
)
public class ConciliacionCargaController {

    private final ServicioConciliacion servicioConciliacion;
    private final ConciliacionResponseMapper mapper;

    public ConciliacionCargaController(
            ServicioConciliacion servicioConciliacion,
            ConciliacionResponseMapper mapper
    ) {
        this.servicioConciliacion = Objects.requireNonNull(
                servicioConciliacion,
                "servicioConciliacion"
        );

        this.mapper = Objects.requireNonNull(
                mapper,
                "mapper"
        );
    }

    // ======================================================
    // E07.3 - API-01: CREAR CONCILIACION
    // E07.5.2 - DOCUMENTACION OPENAPI
    // ======================================================

    @Operation(
            operationId = "crearConciliacion",
            summary = "Crear una conciliacion",
            description = """
                    Recibe dos archivos CSV mediante multipart/form-data.

                    Cada archivo admite como maximo 1 MiB y entre
                    1 y 1000 filas de datos.

                    Cabecera obligatoria:
                    referencia_envio,fecha_registro,unidades,estado

                    Los errores estructurales rechazan la ejecucion.
                    Las filas individualmente invalidas se clasifican
                    segun las reglas de negocio C01-RN-1.0.

                    Una ejecucion valida devuelve un identificador
                    nuevo y un resumen de las clasificaciones.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Conciliacion creada correctamente.",
                    headers = {
                            @Header(
                                    name = "Location",
                                    description = "Ruta del recurso creado.",
                                    schema = @Schema(
                                            type = "string",
                                            example = "/api/v1/conciliaciones/41"
                                    )
                            )
                    },
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation = CrearConciliacionResponse.class
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Solicitud multipart incompleta o invalida.",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation =
                                            ConciliacionCargaExceptionHandler.ErrorHttpResponse.class
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "413",
                    description = "Archivo o solicitud demasiado grande.",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation =
                                            ConciliacionCargaExceptionHandler.ErrorHttpResponse.class
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "415",
                    description = "Formato o codificacion no admitidos.",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation =
                                            ConciliacionCargaExceptionHandler.ErrorHttpResponse.class
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "422",
                    description = "Estructura general del CSV invalida.",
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
                    description = "Indisponibilidad confirmada del servicio de persistencia.",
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
                    description = "Error interno al procesar la solicitud.",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(
                                    implementation =
                                            ConciliacionCargaExceptionHandler.ErrorHttpResponse.class
                            )
                    )
            )
    })
    @PostMapping(
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<CrearConciliacionResponse> crearConciliacion(
            @Parameter(
                    description = "Archivo CSV A: reporte interno.",
                    required = true
            )
            @RequestParam("archivoA") MultipartFile archivoA,

            @Parameter(
                    description = "Archivo CSV B: reporte del operador.",
                    required = true
            )
            @RequestParam("archivoB") MultipartFile archivoB
    ) throws IOException {

        String nombreA = archivoA.getOriginalFilename();
        byte[] bytesA = archivoA.getBytes();

        String nombreB = archivoB.getOriginalFilename();
        byte[] bytesB = archivoB.getBytes();

        ResumenConciliacionPersistida resumen =
                servicioConciliacion.ejecutar(
                        nombreA,
                        bytesA,
                        nombreB,
                        bytesB
                );

        String versionReglas =
                servicioConciliacion.versionReglas();

        CrearConciliacionResponse respuesta =
                mapper.mapear(
                        resumen,
                        versionReglas
                );

        URI location = URI.create(
                "/api/v1/conciliaciones/" + resumen.id()
        );

        return ResponseEntity
                .created(location)
                .body(respuesta);
    }
}
