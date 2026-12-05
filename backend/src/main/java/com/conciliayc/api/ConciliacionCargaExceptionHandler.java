package com.conciliayc.api;

import com.conciliayc.domain.csv.ExcepcionGlobalCsv;

import jakarta.servlet.http.HttpServletRequest;

import org.hibernate.exception.JDBCConnectionException;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessResourceUsageException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.io.IOException;
import java.sql.SQLException;
import java.sql.SQLInvalidAuthorizationSpecException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestControllerAdvice
public class ConciliacionCargaExceptionHandler {

    private static final String RUTA_API_01 =
            "/api/v1/conciliaciones";

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorHttpResponse> manejar(
            Exception excepcion,
            HttpServletRequest solicitud
    ) throws Exception {

        if (!esSolicitudApi01(solicitud)) {
            throw excepcion;
        }

        // La negociacion Accept no pertenece a la matriz
        // de errores aprobada para API-01.
        if (excepcion instanceof HttpMediaTypeNotAcceptableException) {
            throw excepcion;
        }

        ErrorPublico error = clasificar(excepcion);

        ErrorHttpResponse cuerpo = new ErrorHttpResponse(
                error.codigo(),
                error.mensaje(),
                Instant.now().toString(),
                UUID.randomUUID().toString(),
                List.of()
        );

        return ResponseEntity
                .status(error.estado())
                .contentType(MediaType.APPLICATION_JSON)
                .body(cuerpo);
    }

    private boolean esSolicitudApi01(
            HttpServletRequest solicitud
    ) {
        if (!"POST".equals(solicitud.getMethod())) {
            return false;
        }

        String uri = solicitud.getRequestURI();
        String contexto = solicitud.getContextPath();

        if (!uri.startsWith(contexto)) {
            return false;
        }

        String ruta = uri.substring(contexto.length());

        return RUTA_API_01.equals(ruta);
    }

    private ErrorPublico clasificar(Exception excepcion) {

        if (excepcion instanceof ExcepcionGlobalCsv csv) {
            return clasificarCsv(csv.motivo());
        }

        if (contieneTipo(
                excepcion,
                MaxUploadSizeExceededException.class
        )) {
            return new ErrorPublico(
                    HttpStatus.CONTENT_TOO_LARGE,
                    "HTTP_CARGA_EXCESIVA",
                    "La solicitud supera el tamaño permitido."
            );
        }

        if (excepcion instanceof MissingServletRequestPartException falta) {
            return clasificarParteFaltante(
                    falta.getRequestPartName()
            );
        }

        if (excepcion instanceof HttpMediaTypeNotSupportedException) {
            return new ErrorPublico(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "HTTP_TIPO_NO_ADMITIDO",
                    "La solicitud debe utilizar multipart/form-data."
            );
        }

        if (excepcion instanceof MultipartException) {
            return new ErrorPublico(
                    HttpStatus.BAD_REQUEST,
                    "HTTP_MULTIPART_INVALIDO",
                    "No se pudo procesar el formulario de archivos."
            );
        }

        if (excepcion instanceof IOException) {
            return new ErrorPublico(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "HTTP_LECTURA_FALLIDA",
                    "No se pudo procesar el archivo recibido."
            );
        }

        if (esIndisponibilidadOracle(excepcion)) {
            return new ErrorPublico(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "SERVICIO_NO_DISPONIBLE",
                    "El servicio no está disponible temporalmente."
            );
        }

        return new ErrorPublico(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "ERROR_INTERNO",
                "Ocurrió un error interno al procesar la solicitud."
        );
    }

    private ErrorPublico clasificarParteFaltante(
            String nombreParte
    ) {
        if ("archivoA".equals(nombreParte)) {
            return new ErrorPublico(
                    HttpStatus.BAD_REQUEST,
                    "HTTP_ARCHIVO_A_FALTANTE",
                    "Falta la parte obligatoria archivoA."
            );
        }

        if ("archivoB".equals(nombreParte)) {
            return new ErrorPublico(
                    HttpStatus.BAD_REQUEST,
                    "HTTP_ARCHIVO_B_FALTANTE",
                    "Falta la parte obligatoria archivoB."
            );
        }

        return new ErrorPublico(
                HttpStatus.BAD_REQUEST,
                "HTTP_MULTIPART_INVALIDO",
                "No se pudo procesar el formulario de archivos."
        );
    }

    private ErrorPublico clasificarCsv(
            ExcepcionGlobalCsv.Motivo motivo
    ) {
        return switch (motivo) {
            case NOMBRE_AUSENTE -> new ErrorPublico(
                    HttpStatus.BAD_REQUEST,
                    "CSV_NOMBRE_AUSENTE",
                    "El archivo debe tener un nombre."
            );

            case NOMBRE_INVALIDO -> new ErrorPublico(
                    HttpStatus.BAD_REQUEST,
                    "CSV_NOMBRE_INVALIDO",
                    "El nombre del archivo no es válido."
            );

            case ARCHIVO_VACIO -> new ErrorPublico(
                    HttpStatus.BAD_REQUEST,
                    "CSV_ARCHIVO_VACIO",
                    "El archivo está vacío."
            );

            case TAMANIO_EXCEDIDO -> new ErrorPublico(
                    HttpStatus.CONTENT_TOO_LARGE,
                    "CSV_TAMANIO_EXCEDIDO",
                    "El archivo supera el tamaño permitido."
            );

            case EXTENSION_INVALIDA -> new ErrorPublico(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "CSV_EXTENSION_INVALIDA",
                    "El archivo debe tener extensión CSV."
            );

            case UTF8_INVALIDO -> new ErrorPublico(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "CSV_UTF8_INVALIDO",
                    "El archivo no contiene texto UTF-8 válido."
            );

            case TEXTO_VACIO -> new ErrorPublico(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "CSV_TEXTO_VACIO",
                    "El archivo no contiene texto procesable."
            );

            case CARACTER_NUL -> new ErrorPublico(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "CSV_CARACTER_NUL",
                    "El archivo contiene caracteres no permitidos."
            );

            case ENCABEZADO_INVALIDO -> new ErrorPublico(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "CSV_CABECERA_INVALIDA",
                    "La cabecera del archivo no cumple el formato requerido."
            );

            case SALTO_LINEA_INVALIDO -> new ErrorPublico(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "CSV_SALTO_LINEA_INVALIDO",
                    "El archivo contiene saltos de línea no admitidos."
            );

            case SIN_FILAS_DATOS -> new ErrorPublico(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "CSV_SIN_FILAS_DATOS",
                    "El archivo no contiene filas de datos."
            );

            case EXCESO_FILAS -> new ErrorPublico(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "CSV_EXCESO_FILAS",
                    "El archivo supera la cantidad máxima de filas permitida."
            );
        };
    }

    private boolean contieneTipo(
            Throwable excepcion,
            Class<? extends Throwable> tipo
    ) {
        Set<Throwable> visitadas = Collections.newSetFromMap(
                new IdentityHashMap<>()
        );

        Throwable actual = excepcion;

        while (actual != null && visitadas.add(actual)) {
            if (tipo.isInstance(actual)) {
                return true;
            }

            actual = actual.getCause();
        }

        return false;
    }

    private boolean esIndisponibilidadOracle(
            Throwable excepcion
    ) {
        Set<Throwable> visitadas = Collections.newSetFromMap(
                new IdentityHashMap<>()
        );

        Deque<Throwable> pendientes = new ArrayDeque<>();
        pendientes.add(excepcion);

        boolean contextoJdbc = false;
        boolean conexionConfirmada = false;

        while (!pendientes.isEmpty()) {
            Throwable actual = pendientes.removeFirst();

            if (!visitadas.add(actual)) {
                continue;
            }

            // Estos casos no acreditan una caida de Oracle.
            if (actual instanceof DataIntegrityViolationException
                    || actual instanceof InvalidDataAccessResourceUsageException
                    || actual instanceof IllegalArgumentException
                    || actual instanceof IllegalStateException) {
                return false;
            }

            if (actual instanceof CannotGetJdbcConnectionException
                    || actual instanceof JDBCConnectionException
                    || actual instanceof DataAccessResourceFailureException) {
                contextoJdbc = true;
            }

            if (actual instanceof JDBCConnectionException hibernate) {
                SQLException sql = hibernate.getSQLException();

                if (sql != null) {
                    pendientes.addLast(sql);
                }
            }

            if (actual instanceof SQLException sql) {
                contextoJdbc = true;

                String estado = sql.getSQLState();

                if (sql instanceof SQLInvalidAuthorizationSpecException) {
                    return false;
                }

                if (estado != null) {
                    if (estado.startsWith("28")
                            || estado.startsWith("42")
                            || estado.startsWith("23")
                            || "08004".equals(estado)) {
                        return false;
                    }

                    if (estado.startsWith("08")) {
                        conexionConfirmada = true;
                    }
                }

                SQLException siguiente = sql.getNextException();

                if (siguiente != null) {
                    pendientes.addLast(siguiente);
                }
            }

            Throwable causa = actual.getCause();

            if (causa != null) {
                pendientes.addLast(causa);
            }
        }

        return contextoJdbc && conexionConfirmada;
    }

    private record ErrorPublico(
            HttpStatus estado,
            String codigo,
            String mensaje
    ) {
    }

    public record ErrorHttpResponse(
            String codigo,
            String mensaje,
            String fecha,
            String traceId,
            List<Object> detalles
    ) {
    }
}
