package com.conciliayc.api;

import com.conciliayc.api.dto.CrearConciliacionResponse;
import com.conciliayc.application.ResumenConciliacionPersistida;
import com.conciliayc.application.ServicioConciliacion;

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

@RestController
@RequestMapping("/api/v1/conciliaciones")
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
    // ======================================================

    @PostMapping(
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<CrearConciliacionResponse> crearConciliacion(
            @RequestParam("archivoA") MultipartFile archivoA,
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
