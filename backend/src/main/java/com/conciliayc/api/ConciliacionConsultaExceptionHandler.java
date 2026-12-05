package com.conciliayc.api;

import org.hibernate.exception.JDBCConnectionException;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessResourceUsageException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// ==========================================================
// E07.4.5.4.2 — MANEJADOR DE ERRORES GET
//
// Ambito: ConciliacionController (API-02 y API-03).
//
// No modifica ConciliacionCargaExceptionHandler.
// No modifica los contratos exitosos GET.
// No accede a servicios, JPA, JDBC ni Oracle.
// ==========================================================

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(
        assignableTypes = ConciliacionController.class
)
public class ConciliacionConsultaExceptionHandler {

    private static final String CODIGO_400 =
            "HTTP_CONSULTA_INVALIDA";

    private static final String CODIGO_404 =
            "HTTP_CONCILIACION_NO_ENCONTRADA";

    private static final String CODIGO_503 =
            "HTTP_PERSISTENCIA_NO_DISPONIBLE";

    private static final String CODIGO_500 =
            "HTTP_ERROR_INTERNO";

    private static final String MENSAJE_400 =
            "Los parámetros de consulta no son válidos.";

    private static final String MENSAJE_404 =
            "No se encontró la conciliación solicitada.";

    private static final String MENSAJE_503 =
            "El servicio de consulta no está disponible temporalmente.";

    private static final String MENSAJE_500 =
            "No se pudo completar la consulta.";

    private static final int MAX_NIVELES_CAUSA = 32;

    // ======================================================
    // VALIDACIONES EXPLICITAS DEL CONTROLADOR
    //
    // Solo se normalizan los estados 400 y 404 definidos
    // para las validaciones actuales de los GET.
    //
    // Otros ResponseStatusException conservan su
    // tratamiento original mediante relanzamiento.
    // ======================================================

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> manejarEstado(
            ResponseStatusException excepcion
    ) {

        int estado = excepcion.getStatusCode().value();

        if (estado == HttpStatus.BAD_REQUEST.value()) {
            return respuesta(
                    HttpStatus.BAD_REQUEST,
                    CODIGO_400,
                    MENSAJE_400
            );
        }

        if (estado == HttpStatus.NOT_FOUND.value()) {
            return respuesta(
                    HttpStatus.NOT_FOUND,
                    CODIGO_404,
                    MENSAJE_404
            );
        }

        // No inventar la clasificacion de un estado
        // explicitamente declarado pero no aprobado
        // en el contrato actual.

        throw excepcion;
    }

    // ======================================================
    // CONVERSION DE ARGUMENTOS DE SPRING MVC
    //
    // Incluye @PathVariable long id no numerico
    // o fuera del rango permitido por long.
    // ======================================================

    @ExceptionHandler(
            MethodArgumentTypeMismatchException.class
    )
    public ResponseEntity<Map<String, Object>> manejarConversion(
            MethodArgumentTypeMismatchException excepcion
    ) {

        return respuesta(
                HttpStatus.BAD_REQUEST,
                CODIGO_400,
                MENSAJE_400
        );
    }

    // ======================================================
    // FALLOS DE INFRAESTRUCTURA O INESPERADOS
    //
    // La clasificacion examina causas conocidas.
    // No interpreta mensajes ni SQLState por texto.
    //
    // Los fallos inesperados permanecen como HTTP 500.
    // ======================================================

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> manejarInesperada(
            Exception excepcion
    ) {

        if (esIndisponibilidadPersistencia(excepcion)) {
            return respuesta(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    CODIGO_503,
                    MENSAJE_503
            );
        }

        return respuesta(
                HttpStatus.INTERNAL_SERVER_ERROR,
                CODIGO_500,
                MENSAJE_500
        );
    }

    // ======================================================
    // CLASIFICACION CONSERVADORA DE INDISPONIBILIDAD
    //
    // DataAccessResourceFailureException cubre tambien
    // CannotGetJdbcConnectionException.
    //
    // Se reconoce adicionalmente JDBCConnectionException
    // de Hibernate, incluso si llega como causa anidada.
    //
    // Fallos de integridad o uso incorrecto de datos
    // no se clasifican como indisponibilidad.
    // ======================================================

    private static boolean esIndisponibilidadPersistencia(
            Throwable excepcion
    ) {

        if (excepcion instanceof DataIntegrityViolationException
                || excepcion instanceof
                        InvalidDataAccessResourceUsageException) {
            return false;
        }

        Set<Throwable> visitadas =
                Collections.newSetFromMap(
                        new IdentityHashMap<>()
                );

        Throwable actual = excepcion;
        int niveles = 0;

        while (actual != null
                && niveles < MAX_NIVELES_CAUSA
                && visitadas.add(actual)) {

            if (actual instanceof
                    DataAccessResourceFailureException) {
                return true;
            }

            if (actual instanceof JDBCConnectionException) {
                return true;
            }

            actual = actual.getCause();
            niveles++;
        }

        return false;
    }

    // ======================================================
    // CONSTRUCCION UNICA DEL ERROR CONTRACTUAL
    //
    // Exactamente cinco campos.
    // Sin mensajes internos ni trazas.
    // ======================================================

    private static ResponseEntity<Map<String, Object>> respuesta(
            HttpStatus estado,
            String codigo,
            String mensaje
    ) {

        Map<String, Object> cuerpo =
                new LinkedHashMap<>(5);

        cuerpo.put("codigo", codigo);
        cuerpo.put("mensaje", mensaje);
        cuerpo.put("fecha", Instant.now().toString());
        cuerpo.put(
                "traceId",
                UUID.randomUUID().toString()
        );
        cuerpo.put("detalles", List.of());

        return ResponseEntity
                .status(estado)
                .contentType(MediaType.APPLICATION_JSON)
                .body(cuerpo);
    }
}
