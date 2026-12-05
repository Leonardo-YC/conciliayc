package com.conciliayc.api;

import com.conciliayc.application.ServicioConsultaConciliacion;
import com.conciliayc.domain.model.TipoResultado;

import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManagerFactory;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

// ==========================================================
// E07.4.5.4.1 — PRUEBAS DE ACEPTACION GET
//
// Primera tanda RED:
// GET-ERR-01, 02, 03, 04, 06, 08, 09 y 10.
//
// Estas pruebas expresan el contrato futuro.
// NO deben adaptarse para aprobar antes de implementar
// ConciliacionConsultaExceptionHandler.
//
// No ejecutan Tomcat real ni acceden a Oracle/JPA.
// ==========================================================

@WebMvcTest(
        controllers = ConciliacionController.class,
        properties = "spring.main.web-application-type=servlet"
)
@Import(ConciliacionResponseMapper.class)
class ConciliacionConsultaErroresAceptacionTest {

    private static final String BASE =
            "/api/v1/conciliaciones";

    private static final String MARCADOR_INTERNO =
            "SECRETO_SINTETICO_GET_ERR_NO_REAL";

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

    private static final Set<String> CAMPOS_CONTRACTUALES =
            Set.of(
                    "codigo",
                    "mensaje",
                    "fecha",
                    "traceId",
                    "detalles"
            );

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext contexto;

    @MockitoBean
    private ServicioConsultaConciliacion servicioConsulta;

    // ======================================================
    // AISLAMIENTO DEL CONTEXTO
    // ======================================================

    @BeforeEach
    void verificarAislamiento() {

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionController.class
                ).length
        );

        // El advice de API-01 debe estar presente.
        // Posteriormente comprobaremos su convivencia
        // con el nuevo advice GET.

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionCargaExceptionHandler.class
                ).length
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        DataSource.class, false, false
                ).length
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        EntityManagerFactory.class, false, false
                ).length
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        JpaRepository.class, false, false
                ).length
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        JdbcTemplate.class, false, false
                ).length
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        PlatformTransactionManager.class,
                        false,
                        false
                ).length
        );

        assertTrue(
                mockingDetails(servicioConsulta).isMock()
        );

        assertSame(
                servicioConsulta,
                contexto.getBean(
                        ServicioConsultaConciliacion.class
                )
        );
    }

    // ======================================================
    // CAPTURA DE RESULTADOS
    //
    // Distingue una respuesta de MockMvc de una excepcion
    // propagada. No inventa un codigo HTTP.
    // ======================================================

    private record Captura(
            Integer http,
            String contentType,
            String cuerpo,
            String excepcionResuelta,
            Exception excepcionPropagada
    ) {
    }

    private static String tiposExcepcion(Throwable error) {

        if (error == null) {
            return "NINGUNA";
        }

        StringBuilder resultado = new StringBuilder();
        Throwable actual = error;
        int profundidad = 0;

        while (actual != null && profundidad < 16) {

            if (profundidad > 0) {
                resultado.append(" -> ");
            }

            resultado.append(
                    actual.getClass().getSimpleName()
            );

            Throwable siguiente = actual.getCause();

            if (siguiente == actual) {
                break;
            }

            actual = siguiente;
            profundidad++;
        }

        return resultado.toString();
    }

    private static String camposJson(String cuerpo) {

        if (cuerpo == null || cuerpo.isBlank()) {
            return "AUSENTE";
        }

        try {
            Object valor = JsonPath.read(cuerpo, "$");

            if (valor instanceof Map<?, ?> mapa) {
                return mapa.keySet()
                        .stream()
                        .map(String::valueOf)
                        .sorted()
                        .collect(Collectors.joining(","));
            }

            return "JSON_NO_OBJETO";

        } catch (RuntimeException error) {
            return "NO_JSON";
        }
    }

    private Captura observar(
            String caso,
            MockHttpServletRequestBuilder solicitud
    ) {

        final MvcResult resultado;

        try {
            resultado = mockMvc.perform(solicitud)
                    .andReturn();

        } catch (Exception error) {

            System.out.printf(
                    "GET-ERR-RED | caso=%s "
                    + "| resultado=EXCEPCION_PROPAGADA "
                    + "| http=SIN_RESPUESTA "
                    + "| excepciones=%s%n",
                    caso,
                    tiposExcepcion(error)
            );

            return new Captura(
                    null,
                    null,
                    null,
                    "NO_DISPONIBLE",
                    error
            );
        }

        final String cuerpo;

        try {
            cuerpo = resultado.getResponse()
                    .getContentAsString(
                            StandardCharsets.UTF_8
                    );

        } catch (UnsupportedEncodingException error) {

            // Defecto tecnico al leer la respuesta
            // de prueba. NO es un resultado RED
            // contractual esperado.

            throw new AssertionError(
                    "DEFECTO_PRUEBA: no se pudo leer "
                            + "el cuerpo HTTP",
                    error
            );
        }

        int estado = resultado.getResponse().getStatus();

        String contentType =
                resultado.getResponse().getContentType();

        String resuelta = tiposExcepcion(
                resultado.getResolvedException()
        );

        System.out.printf(
                "GET-ERR-RED | caso=%s "
                + "| resultado=RESPUESTA_HTTP "
                + "| http=%d "
                + "| contentType=%s "
                + "| camposJson=%s "
                + "| excepcionResuelta=%s "
                + "| marcadorInternoVisible=%s%n",
                caso,
                estado,
                contentType == null
                        ? "AUSENTE"
                        : contentType,
                camposJson(cuerpo),
                resuelta,
                cuerpo.contains(MARCADOR_INTERNO)
        );

        return new Captura(
                estado,
                contentType,
                cuerpo,
                resuelta,
                null
        );
    }

    // ======================================================
    // CONTRATO DE ACEPTACION
    //
    // Este metodo es ESTRICTO.
    // Un incumplimiento debe generar fallo JUnit.
    // ======================================================

    private static void exigirContrato(
            String caso,
            Captura captura,
            int estadoEsperado,
            String codigoEsperado,
            String mensajeEsperado
    ) {

        if (captura.excepcionPropagada() != null) {

            fail(
                    "RED_CONTRATO [" + caso + "]: "
                    + "EXCEPCION_PROPAGADA; "
                    + "sin respuesta HTTP disponible. "
                    + tiposExcepcion(
                            captura.excepcionPropagada()
                    )
            );
        }

        assertNotNull(
                captura.http(),
                "RED_CONTRATO [" + caso + "]: "
                        + "sin estado HTTP"
        );

        assertEquals(
                Integer.valueOf(estadoEsperado),
                captura.http(),
                "RED_CONTRATO [" + caso + "]: "
                        + "estado HTTP incorrecto"
        );

        assertNotNull(
                captura.contentType(),
                "RED_CONTRATO [" + caso + "]: "
                        + "Content-Type ausente"
        );

        assertTrue(
                captura.contentType()
                        .toLowerCase(Locale.ROOT)
                        .startsWith("application/json"),
                "RED_CONTRATO [" + caso + "]: "
                        + "se esperaba application/json"
        );

        String cuerpo = captura.cuerpo();

        assertNotNull(
                cuerpo,
                "RED_CONTRATO [" + caso + "]: "
                        + "cuerpo ausente"
        );

        assertFalse(
                cuerpo.isBlank(),
                "RED_CONTRATO [" + caso + "]: "
                        + "cuerpo HTTP vacio"
        );

        final Object objeto;

        try {
            objeto = JsonPath.read(cuerpo, "$");

        } catch (RuntimeException error) {

            fail(
                    "RED_CONTRATO [" + caso + "]: "
                            + "cuerpo no es JSON valido",
                    error
            );

            return;
        }

        Map<?, ?> json = assertInstanceOf(
                Map.class,
                objeto,
                "RED_CONTRATO [" + caso + "]: "
                        + "raiz JSON no es un objeto"
        );

        assertEquals(
                CAMPOS_CONTRACTUALES,
                json.keySet(),
                "RED_CONTRATO [" + caso + "]: "
                        + "campos JSON incorrectos"
        );

        assertEquals(
                codigoEsperado,
                json.get("codigo"),
                "RED_CONTRATO [" + caso + "]: "
                        + "codigo publico incorrecto"
        );

        assertEquals(
                mensajeEsperado,
                json.get("mensaje"),
                "RED_CONTRATO [" + caso + "]: "
                        + "mensaje publico incorrecto"
        );

        String fecha = assertInstanceOf(
                String.class,
                json.get("fecha"),
                "fecha debe ser String"
        );

        assertTrue(
                fecha.endsWith("Z"),
                "fecha debe expresarse en UTC"
        );

        assertDoesNotThrow(
                () -> Instant.parse(fecha),
                "fecha ISO 8601 invalida"
        );

        String traceId = assertInstanceOf(
                String.class,
                json.get("traceId"),
                "traceId debe ser String"
        );

        assertEquals(
                36,
                traceId.length(),
                "traceId debe ser un UUID canonico"
        );

        assertDoesNotThrow(
                () -> UUID.fromString(traceId),
                "traceId no es un UUID valido"
        );

        List<?> detalles = assertInstanceOf(
                List.class,
                json.get("detalles"),
                "detalles debe ser un arreglo JSON"
        );

        assertTrue(
                detalles.isEmpty(),
                "Los errores de esta tanda "
                        + "no necesitan detalles adicionales"
        );

        // Controles de no divulgacion.
        // No imprimimos el cuerpo completo en consola.

        assertFalse(
                cuerpo.contains(MARCADOR_INTERNO),
                "La respuesta expone diagnostico sintetico"
        );

        String minusculas =
                cuerpo.toLowerCase(Locale.ROOT);

        assertFalse(
                minusculas.contains("jdbc:"),
                "La respuesta expone una conexion JDBC"
        );

        assertFalse(
                minusculas.contains("ora-"),
                "La respuesta expone detalles Oracle"
        );

        assertFalse(
                minusculas.contains("java.lang."),
                "La respuesta expone clases Java"
        );

        assertFalse(
                minusculas.contains("org.hibernate."),
                "La respuesta expone detalles Hibernate"
        );
    }

    // ======================================================
    // GET-ERR-01 — API-02: ID CERO
    // ======================================================

    @Test
    void getErr01IdCeroDebeDevolver400Contractual() {

        Captura captura = observar(
                "GET-ERR-01",
                get(BASE + "/0")
                        .accept("application/json")
        );

        verifyNoInteractions(servicioConsulta);

        exigirContrato(
                "GET-ERR-01",
                captura,
                400,
                CODIGO_400,
                MENSAJE_400
        );
    }

    // ======================================================
    // GET-ERR-02 — API-02: ID NO NUMERICO
    // ======================================================

    @Test
    void getErr02IdNoNumericoDebeDevolver400Contractual() {

        Captura captura = observar(
                "GET-ERR-02",
                get(BASE + "/abc")
                        .accept("application/json")
        );

        verifyNoInteractions(servicioConsulta);

        exigirContrato(
                "GET-ERR-02",
                captura,
                400,
                CODIGO_400,
                MENSAJE_400
        );
    }

    // ======================================================
    // GET-ERR-03 — API-02: CONCILIACION INEXISTENTE
    // ======================================================

    @Test
    void getErr03Api02InexistenteDebeDevolver404Contractual() {

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenThrow(
                        new NoSuchElementException(
                                "INEXISTENTE_SINTETICO"
                        )
                );

        Captura captura = observar(
                "GET-ERR-03",
                get(BASE + "/41")
                        .accept("application/json")
        );

        verify(servicioConsulta, times(1))
                .obtenerConciliacion(41L);

        verifyNoMoreInteractions(servicioConsulta);

        exigirContrato(
                "GET-ERR-03",
                captura,
                404,
                CODIGO_404,
                MENSAJE_404
        );
    }

    // ======================================================
    // GET-ERR-04 — API-02: PERSISTENCIA INDISPONIBLE
    // ======================================================

    @Test
    void getErr04Api02PersistenciaDebeDevolver503() {

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenThrow(
                        new DataAccessResourceFailureException(
                                MARCADOR_INTERNO
                        )
                );

        Captura captura = observar(
                "GET-ERR-04",
                get(BASE + "/41")
                        .accept("application/json")
        );

        verify(servicioConsulta, times(1))
                .obtenerConciliacion(41L);

        verifyNoMoreInteractions(servicioConsulta);

        exigirContrato(
                "GET-ERR-04",
                captura,
                503,
                CODIGO_503,
                MENSAJE_503
        );
    }

    // ======================================================
    // GET-ERR-06 — API-03: ESTADO INVALIDO
    // ======================================================

    @Test
    void getErr06EstadoInvalidoDebeDevolver400Contractual() {

        Captura captura = observar(
                "GET-ERR-06",
                get(BASE + "/41/resultados")
                        .param(
                                "estado",
                                "ESTADO_INEXISTENTE"
                        )
                        .accept("application/json")
        );

        verifyNoInteractions(servicioConsulta);

        exigirContrato(
                "GET-ERR-06",
                captura,
                400,
                CODIGO_400,
                MENSAJE_400
        );
    }

    // ======================================================
    // GET-ERR-08 — API-03: CONCILIACION INEXISTENTE
    // ======================================================

    @Test
    void getErr08Api03InexistenteDebeDevolver404Contractual() {

        when(servicioConsulta.consultarResultados(
                eq(41L),
                nullable(TipoResultado.class),
                nullable(Integer.class),
                nullable(Integer.class)
        )).thenThrow(
                new NoSuchElementException(
                        "INEXISTENTE_SINTETICO"
                )
        );

        Captura captura = observar(
                "GET-ERR-08",
                get(BASE + "/41/resultados")
                        .accept("application/json")
        );

        verify(servicioConsulta, times(1))
                .consultarResultados(
                        eq(41L),
                        nullable(TipoResultado.class),
                        nullable(Integer.class),
                        nullable(Integer.class)
                );

        verifyNoMoreInteractions(servicioConsulta);

        exigirContrato(
                "GET-ERR-08",
                captura,
                404,
                CODIGO_404,
                MENSAJE_404
        );
    }

    // ======================================================
    // GET-ERR-09 — API-03: PERSISTENCIA INDISPONIBLE
    // ======================================================

    @Test
    void getErr09Api03PersistenciaDebeDevolver503() {

        when(servicioConsulta.consultarResultados(
                eq(41L),
                nullable(TipoResultado.class),
                nullable(Integer.class),
                nullable(Integer.class)
        )).thenThrow(
                new DataAccessResourceFailureException(
                        MARCADOR_INTERNO
                )
        );

        Captura captura = observar(
                "GET-ERR-09",
                get(BASE + "/41/resultados")
                        .accept("application/json")
        );

        verify(servicioConsulta, times(1))
                .consultarResultados(
                        eq(41L),
                        nullable(TipoResultado.class),
                        nullable(Integer.class),
                        nullable(Integer.class)
                );

        verifyNoMoreInteractions(servicioConsulta);

        exigirContrato(
                "GET-ERR-09",
                captura,
                503,
                CODIGO_503,
                MENSAJE_503
        );
    }

    // ======================================================
    // GET-ERR-10 — API-02: FALLO INESPERADO
    // ======================================================

    @Test
    void getErr10FalloInesperadoDebeDevolver500Neutral() {

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenThrow(
                        new IllegalStateException(
                                MARCADOR_INTERNO
                        )
                );

        Captura captura = observar(
                "GET-ERR-10",
                get(BASE + "/41")
                        .accept("application/json")
        );

        verify(servicioConsulta, times(1))
                .obtenerConciliacion(41L);

        verifyNoMoreInteractions(servicioConsulta);

        exigirContrato(
                "GET-ERR-10",
                captura,
                500,
                CODIGO_500,
                MENSAJE_500
        );
    }
}
