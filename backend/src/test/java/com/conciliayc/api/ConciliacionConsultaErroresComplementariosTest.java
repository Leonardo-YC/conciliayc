package com.conciliayc.api;

import com.conciliayc.application.ServicioConsultaConciliacion;

import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManagerFactory;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

// ==========================================================
// E07.4.5.4.3B.1 — ERRORES COMPLEMENTARIOS GET
//
// B1-01 a B1-07.
//
// API-03: identificadores y parametros invalidos.
//
// Se usa el controlador real, los advices reales
// y ServicioConsultaConciliacion sustituido por Mockito.
//
// No se inicia Tomcat, Oracle ni persistencia real.
// ==========================================================

@WebMvcTest(
        controllers = ConciliacionController.class,
        properties = "spring.main.web-application-type=servlet"
)
@Import(ConciliacionResponseMapper.class)
class ConciliacionConsultaErroresComplementariosTest {

    private static final String RUTA_RESULTADOS =
            "/api/v1/conciliaciones/41/resultados";

    private static final String CODIGO_400 =
            "HTTP_CONSULTA_INVALIDA";

    private static final String MENSAJE_400 =
            "Los parámetros de consulta no son válidos.";

    private static final String MARCADOR_INTERNO =
            "SECRETO_SINTETICO_B1_NO_REAL";

    private static final Set<String> CAMPOS_ERROR =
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
    // AISLAMIENTO MVC Y PERSISTENCIA
    // ======================================================

    @BeforeEach
    void verificarAislamiento() {

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionController.class
                ).length,
                "Falta el controlador GET"
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionConsultaExceptionHandler.class
                ).length,
                "Falta el advice GET"
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionCargaExceptionHandler.class
                ).length,
                "Falta el advice API-01"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        DataSource.class, false, false
                ).length,
                "No debe existir DataSource"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        EntityManagerFactory.class, false, false
                ).length,
                "No debe existir EntityManagerFactory"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        JpaRepository.class, false, false
                ).length,
                "No deben existir repositorios JPA"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        JdbcTemplate.class, false, false
                ).length,
                "No debe existir JdbcTemplate"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        PlatformTransactionManager.class,
                        false,
                        false
                ).length,
                "No debe existir TransactionManager"
        );

        assertTrue(
                mockingDetails(servicioConsulta).isMock(),
                "El servicio debe ser Mockito"
        );

        assertSame(
                servicioConsulta,
                contexto.getBean(
                        ServicioConsultaConciliacion.class
                )
        );
    }

    // ======================================================
    // ASERCION CONTRACTUAL COMPARTIDA
    // ======================================================

    private void verificar400Contractual(
            String caso,
            MockHttpServletRequestBuilder solicitud,
            Class<? extends Exception> excepcionEsperada
    ) throws Exception {

        MvcResult resultado = mockMvc.perform(
                solicitud.accept(MediaType.APPLICATION_JSON)
        ).andReturn();

        HandlerMethod controlador = assertInstanceOf(
                HandlerMethod.class,
                resultado.getHandler(),
                caso + ": solicitud sin controlador identificado"
        );

        assertEquals(
                ConciliacionController.class,
                controlador.getBeanType(),
                caso + ": controlador inesperado"
        );

        // El rechazo ocurre antes de consultar datos.

        verifyNoInteractions(servicioConsulta);

        assertEquals(
                400,
                resultado.getResponse().getStatus(),
                caso + ": HTTP inesperado"
        );

        Exception resuelta =
                resultado.getResolvedException();

        assertNotNull(
                resuelta,
                caso + ": no se registro excepcion resuelta"
        );

        assertInstanceOf(
                excepcionEsperada,
                resuelta,
                caso + ": mecanismo de rechazo inesperado"
        );

        String contentType =
                resultado.getResponse().getContentType();

        assertNotNull(
                contentType,
                caso + ": Content-Type ausente"
        );

        assertTrue(
                contentType.startsWith(
                        MediaType.APPLICATION_JSON_VALUE
                ),
                caso + ": la respuesta no es JSON"
        );

        String cuerpo = resultado.getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertFalse(
                cuerpo.isBlank(),
                caso + ": cuerpo JSON vacio"
        );

        Object objeto = JsonPath.read(cuerpo, "$");

        Map<?, ?> json = assertInstanceOf(
                Map.class,
                objeto,
                caso + ": raiz JSON incorrecta"
        );

        assertEquals(
                CAMPOS_ERROR,
                json.keySet(),
                caso + ": los cinco campos no coinciden"
        );

        assertEquals(
                CODIGO_400,
                json.get("codigo"),
                caso + ": codigo publico incorrecto"
        );

        assertEquals(
                MENSAJE_400,
                json.get("mensaje"),
                caso + ": mensaje publico incorrecto"
        );

        String fecha = assertInstanceOf(
                String.class,
                json.get("fecha"),
                caso + ": fecha debe ser String"
        );

        assertTrue(
                fecha.endsWith("Z"),
                caso + ": fecha no expresada en UTC"
        );

        assertDoesNotThrow(
                () -> Instant.parse(fecha),
                caso + ": fecha ISO 8601 invalida"
        );

        String traceId = assertInstanceOf(
                String.class,
                json.get("traceId"),
                caso + ": traceId debe ser String"
        );

        assertEquals(
                36,
                traceId.length(),
                caso + ": UUID no canonico"
        );

        UUID uuid = assertDoesNotThrow(
                () -> UUID.fromString(traceId),
                caso + ": traceId invalido"
        );

        assertEquals(
                uuid.toString(),
                traceId,
                caso + ": representacion UUID incorrecta"
        );

        List<?> detalles = assertInstanceOf(
                List.class,
                json.get("detalles"),
                caso + ": detalles debe ser arreglo"
        );

        assertTrue(
                detalles.isEmpty(),
                caso + ": no se esperan detalles adicionales"
        );

        // Ausencia de diagnosticos internos.
        // El contrato publica solo constantes neutrales.

        assertFalse(
                cuerpo.contains(MARCADOR_INTERNO),
                caso + ": marcador interno expuesto"
        );

        String minusculas =
                cuerpo.toLowerCase(Locale.ROOT);

        assertFalse(
                minusculas.contains("jdbc:"),
                caso + ": informacion JDBC expuesta"
        );

        assertFalse(
                minusculas.contains("ora-"),
                caso + ": diagnostico Oracle expuesto"
        );

        assertFalse(
                minusculas.contains("java.lang."),
                caso + ": clase Java expuesta"
        );

        assertFalse(
                minusculas.contains("org.hibernate."),
                caso + ": diagnostico Hibernate expuesto"
        );

        assertFalse(
                minusculas.contains("org.springframework."),
                caso + ": diagnostico Spring expuesto"
        );

        assertFalse(
                minusculas.contains("password"),
                caso + ": posible secreto expuesto"
        );

        System.out.printf(
                "B1 | caso=%s | http=400 "
                + "| codigo=%s | campos=5 "
                + "| excepcion=%s | contrato=OK%n",
                caso,
                CODIGO_400,
                resuelta.getClass().getSimpleName()
        );
    }

    // ======================================================
    // B1-01 — API-03: ID CERO
    // ======================================================

    @Test
    void b101IdCeroDebeDevolver400Contractual()
            throws Exception {

        verificar400Contractual(
                "B1-01",
                get("/api/v1/conciliaciones/0/resultados"),
                ResponseStatusException.class
        );
    }

    // ======================================================
    // B1-02 — API-03: ID NO NUMERICO
    // ======================================================

    @Test
    void b102IdNoNumericoDebeDevolver400Contractual()
            throws Exception {

        verificar400Contractual(
                "B1-02",
                get("/api/v1/conciliaciones/abc/resultados"),
                MethodArgumentTypeMismatchException.class
        );
    }

    // ======================================================
    // B1-03 — API-03: ID FUERA DE RANGO LONG
    // ======================================================

    @Test
    void b103IdFueraDeLongDebeDevolver400Contractual()
            throws Exception {

        verificar400Contractual(
                "B1-03",
                get(
                    "/api/v1/conciliaciones/"
                    + "9223372036854775808/resultados"
                ),
                MethodArgumentTypeMismatchException.class
        );
    }

    // ======================================================
    // B1-04 — API-03: PAGINA NEGATIVA
    // ======================================================

    @Test
    void b104PaginaNegativaDebeDevolver400Contractual()
            throws Exception {

        verificar400Contractual(
                "B1-04",
                get(RUTA_RESULTADOS)
                        .param("pagina", "-1"),
                ResponseStatusException.class
        );
    }

    // ======================================================
    // B1-05 — API-03: PAGINA NO NUMERICA
    // ======================================================

    @Test
    void b105PaginaNoNumericaDebeDevolver400Contractual()
            throws Exception {

        verificar400Contractual(
                "B1-05",
                get(RUTA_RESULTADOS)
                        .param("pagina", "abc"),
                ResponseStatusException.class
        );
    }

    // ======================================================
    // B1-06 — API-03: TAMANIO SUPERIOR A 100
    // ======================================================

    @Test
    void b106Tamanio101DebeDevolver400Contractual()
            throws Exception {

        verificar400Contractual(
                "B1-06",
                get(RUTA_RESULTADOS)
                        .param("tamanio", "101"),
                ResponseStatusException.class
        );
    }

    // ======================================================
    // B1-07 — API-03: TAMANIO NO NUMERICO
    // ======================================================

    @Test
    void b107TamanioNoNumericoDebeDevolver400Contractual()
            throws Exception {

        verificar400Contractual(
                "B1-07",
                get(RUTA_RESULTADOS)
                        .param("tamanio", "abc"),
                ResponseStatusException.class
        );
    }

    // BEGIN E07.4.5.4.3B2A

    private static final String B2_DIAGNOSTICO =
            "SECRETO_SINTETICO_B2A_NO_REAL";

    private static final String B2_CODIGO_503 =
            "HTTP_PERSISTENCIA_NO_DISPONIBLE";

    private static final String B2_CODIGO_500 =
            "HTTP_ERROR_INTERNO";

    private static final String B2_MENSAJE_503 =
            "El servicio de consulta no está disponible temporalmente.";

    private static final String B2_MENSAJE_500 =
            "No se pudo completar la consulta.";

    // ======================================================
    // HELPER: CONTRATO 500 / 503
    // ======================================================

    private void verificarContratoB2(
            String caso,
            org.springframework.test.web.servlet.request
                    .MockHttpServletRequestBuilder solicitud,
            int httpEsperado,
            String codigoEsperado,
            String mensajeEsperado
    ) throws Exception {

        MvcResult resultado = mockMvc.perform(
                solicitud.accept(MediaType.APPLICATION_JSON)
        ).andReturn();

        org.springframework.web.method.HandlerMethod manejador =
                assertInstanceOf(
                        org.springframework.web.method.HandlerMethod.class,
                        resultado.getHandler(),
                        caso + ": controlador no identificado"
                );

        assertEquals(
                ConciliacionController.class,
                manejador.getBeanType(),
                caso + ": controlador incorrecto"
        );

        assertEquals(
                httpEsperado,
                resultado.getResponse().getStatus(),
                caso + ": estado HTTP incorrecto"
        );

        assertNotNull(
                resultado.getResolvedException(),
                caso + ": excepcion no registrada como resuelta"
        );

        String contentType =
                resultado.getResponse().getContentType();

        assertNotNull(
                contentType,
                caso + ": Content-Type ausente"
        );

        assertTrue(
                contentType.toLowerCase(Locale.ROOT)
                        .startsWith("application/json"),
                caso + ": respuesta no JSON"
        );

        String cuerpo = resultado.getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertFalse(
                cuerpo.isBlank(),
                caso + ": cuerpo vacio"
        );

        Object objeto = JsonPath.read(cuerpo, "$");

        Map<?, ?> json = assertInstanceOf(
                Map.class,
                objeto,
                caso + ": raiz JSON incorrecta"
        );

        assertEquals(
                Set.of(
                        "codigo",
                        "mensaje",
                        "fecha",
                        "traceId",
                        "detalles"
                ),
                json.keySet(),
                caso + ": campos contractuales incorrectos"
        );

        assertEquals(
                codigoEsperado,
                json.get("codigo"),
                caso + ": codigo publico incorrecto"
        );

        assertEquals(
                mensajeEsperado,
                json.get("mensaje"),
                caso + ": mensaje publico incorrecto"
        );

        String fecha = assertInstanceOf(
                String.class,
                json.get("fecha"),
                caso + ": fecha no es String"
        );

        assertTrue(
                fecha.endsWith("Z"),
                caso + ": fecha no expresada en UTC"
        );

        assertDoesNotThrow(
                () -> Instant.parse(fecha),
                caso + ": fecha ISO 8601 invalida"
        );

        String traceId = assertInstanceOf(
                String.class,
                json.get("traceId"),
                caso + ": traceId no es String"
        );

        assertEquals(
                36,
                traceId.length(),
                caso + ": UUID no canonico"
        );

        UUID uuid = assertDoesNotThrow(
                () -> UUID.fromString(traceId),
                caso + ": UUID invalido"
        );

        assertEquals(
                uuid.toString(),
                traceId,
                caso + ": representacion UUID incorrecta"
        );

        List<?> detalles = assertInstanceOf(
                List.class,
                json.get("detalles"),
                caso + ": detalles no es arreglo JSON"
        );

        assertTrue(
                detalles.isEmpty(),
                caso + ": detalles inesperados"
        );

        assertFalse(
                cuerpo.contains(B2_DIAGNOSTICO),
                caso + ": diagnostico sintetico expuesto"
        );

        String minusculas =
                cuerpo.toLowerCase(Locale.ROOT);

        for (String prohibido : new String[] {
                "jdbc:",
                "ora-",
                "sqlstate",
                "password",
                "java.lang.",
                "org.hibernate.",
                "org.springframework."
        }) {
            assertFalse(
                    minusculas.contains(prohibido),
                    caso + ": informacion interna expuesta: "
                            + prohibido
            );
        }

        System.out.printf(
                "B2A | caso=%s | http=%d | codigo=%s "
                + "| campos=5 | contrato=OK%n",
                caso,
                httpEsperado,
                codigoEsperado
        );
    }

    // ======================================================
    // B2-01 — CAUSA ANIDADA DE INDISPONIBILIDAD
    // ======================================================

    @Test
    void b201RuntimeConCausaPersistenciaDebeDevolver503()
            throws Exception {

        RuntimeException fallo = new RuntimeException(
                B2_DIAGNOSTICO,
                new org.springframework.dao
                        .DataAccessResourceFailureException(
                                B2_DIAGNOSTICO
                        )
        );

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenThrow(fallo);

        verificarContratoB2(
                "B2-01",
                get("/api/v1/conciliaciones/41"),
                503,
                B2_CODIGO_503,
                B2_MENSAJE_503
        );

        verify(servicioConsulta, times(1))
                .obtenerConciliacion(41L);

        verifyNoMoreInteractions(servicioConsulta);
    }

    // ======================================================
    // B2-02 — CANNOT GET JDBC CONNECTION
    // ======================================================

    @Test
    void b202CannotGetJdbcConnectionDebeDevolver503()
            throws Exception {

        java.sql.SQLException causa = new java.sql.SQLException(
                B2_DIAGNOSTICO,
                "08001"
        );

        org.springframework.jdbc.CannotGetJdbcConnectionException fallo =
                new org.springframework.jdbc
                        .CannotGetJdbcConnectionException(
                                B2_DIAGNOSTICO,
                                causa
                        );

        when(servicioConsulta.consultarResultados(
                org.mockito.ArgumentMatchers.eq(41L),
                org.mockito.ArgumentMatchers.nullable(
                        com.conciliayc.domain.model.TipoResultado.class
                ),
                org.mockito.ArgumentMatchers.nullable(Integer.class),
                org.mockito.ArgumentMatchers.nullable(Integer.class)
        )).thenThrow(fallo);

        verificarContratoB2(
                "B2-02",
                get(RUTA_RESULTADOS),
                503,
                B2_CODIGO_503,
                B2_MENSAJE_503
        );

        verify(servicioConsulta, times(1))
                .consultarResultados(
                        org.mockito.ArgumentMatchers.eq(41L),
                        org.mockito.ArgumentMatchers.nullable(
                                com.conciliayc.domain.model.TipoResultado.class
                        ),
                        org.mockito.ArgumentMatchers.nullable(Integer.class),
                        org.mockito.ArgumentMatchers.nullable(Integer.class)
                );

        verifyNoMoreInteractions(servicioConsulta);
    }

    // ======================================================
    // B2-03 — JDBC CONNECTION EXCEPTION DE HIBERNATE
    // ======================================================

    @Test
    void b203HibernateJdbcConnectionDebeDevolver503()
            throws Exception {

        java.sql.SQLException causa = new java.sql.SQLException(
                B2_DIAGNOSTICO,
                "08001"
        );

        org.hibernate.exception.JDBCConnectionException fallo =
                new org.hibernate.exception.JDBCConnectionException(
                        B2_DIAGNOSTICO,
                        causa
                );

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenThrow(fallo);

        verificarContratoB2(
                "B2-03",
                get("/api/v1/conciliaciones/41"),
                503,
                B2_CODIGO_503,
                B2_MENSAJE_503
        );

        verify(servicioConsulta, times(1))
                .obtenerConciliacion(41L);

        verifyNoMoreInteractions(servicioConsulta);
    }

    // ======================================================
    // B2-04 — VIOLACION DE INTEGRIDAD: NO ES 503
    // ======================================================

    @Test
    void b204IntegridadNoDebeConvertirseEn503()
            throws Exception {

        org.springframework.dao.DataIntegrityViolationException fallo =
                new org.springframework.dao
                        .DataIntegrityViolationException(
                                B2_DIAGNOSTICO
                        );

        when(servicioConsulta.consultarResultados(
                org.mockito.ArgumentMatchers.eq(41L),
                org.mockito.ArgumentMatchers.nullable(
                        com.conciliayc.domain.model.TipoResultado.class
                ),
                org.mockito.ArgumentMatchers.nullable(Integer.class),
                org.mockito.ArgumentMatchers.nullable(Integer.class)
        )).thenThrow(fallo);

        verificarContratoB2(
                "B2-04",
                get(RUTA_RESULTADOS),
                500,
                B2_CODIGO_500,
                B2_MENSAJE_500
        );

        verify(servicioConsulta, times(1))
                .consultarResultados(
                        org.mockito.ArgumentMatchers.eq(41L),
                        org.mockito.ArgumentMatchers.nullable(
                                com.conciliayc.domain.model.TipoResultado.class
                        ),
                        org.mockito.ArgumentMatchers.nullable(Integer.class),
                        org.mockito.ArgumentMatchers.nullable(Integer.class)
                );

        verifyNoMoreInteractions(servicioConsulta);
    }

    // ======================================================
    // B2-05 — USO INCORRECTO DE PERSISTENCIA: NO ES 503
    // ======================================================

    @Test
    void b205UsoIncorrectoPersistenciaDebeDevolver500()
            throws Exception {

        org.springframework.dao.InvalidDataAccessResourceUsageException fallo =
                new org.springframework.dao
                        .InvalidDataAccessResourceUsageException(
                                B2_DIAGNOSTICO
                        );

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenThrow(fallo);

        verificarContratoB2(
                "B2-05",
                get("/api/v1/conciliaciones/41"),
                500,
                B2_CODIGO_500,
                B2_MENSAJE_500
        );

        verify(servicioConsulta, times(1))
                .obtenerConciliacion(41L);

        verifyNoMoreInteractions(servicioConsulta);
    }

    // ======================================================
    // B2-06 — CAUSA ANIDADA NO RECONOCIDA: HTTP 500
    // ======================================================

    @Test
    void b206CausaInesperadaDebeDevolver500()
            throws Exception {

        RuntimeException fallo = new RuntimeException(
                B2_DIAGNOSTICO,
                new IllegalArgumentException(
                        B2_DIAGNOSTICO
                )
        );

        when(servicioConsulta.consultarResultados(
                org.mockito.ArgumentMatchers.eq(41L),
                org.mockito.ArgumentMatchers.nullable(
                        com.conciliayc.domain.model.TipoResultado.class
                ),
                org.mockito.ArgumentMatchers.nullable(Integer.class),
                org.mockito.ArgumentMatchers.nullable(Integer.class)
        )).thenThrow(fallo);

        verificarContratoB2(
                "B2-06",
                get(RUTA_RESULTADOS),
                500,
                B2_CODIGO_500,
                B2_MENSAJE_500
        );

        verify(servicioConsulta, times(1))
                .consultarResultados(
                        org.mockito.ArgumentMatchers.eq(41L),
                        org.mockito.ArgumentMatchers.nullable(
                                com.conciliayc.domain.model.TipoResultado.class
                        ),
                        org.mockito.ArgumentMatchers.nullable(Integer.class),
                        org.mockito.ArgumentMatchers.nullable(Integer.class)
                );

        verifyNoMoreInteractions(servicioConsulta);
    }

    // END E07.4.5.4.3B2A

    // BEGIN E07.4.5.4.3B2B

    // ======================================================
    // UTILIDAD OBSERVACIONAL: IDENTIFICAR LA EXCEPCION
    // ORIGINAL EN UNA CADENA DE CAUSAS
    //
    // Usa identidad, no mensajes ni nombres de clases.
    // Protege frente a ciclos y recorridos excesivos.
    // ======================================================

    private static boolean b207ContieneInstancia(
            Throwable encontrada,
            Throwable esperada
    ) {

        java.util.Set<Throwable> visitadas =
                java.util.Collections.newSetFromMap(
                        new java.util.IdentityHashMap<
                                Throwable, Boolean>()
                );

        Throwable actual = encontrada;
        int profundidad = 0;

        while (actual != null
                && profundidad < 32
                && visitadas.add(actual)) {

            if (actual == esperada) {
                return true;
            }

            actual = actual.getCause();
            profundidad++;
        }

        return false;
    }

    // ======================================================
    // UTILIDAD OBSERVACIONAL: REGISTRAR TIPOS
    //
    // No publica mensajes, trazas ni causas completas.
    // ======================================================

    private static String b207TiposExcepcion(
            Throwable excepcion
    ) {

        if (excepcion == null) {
            return "NINGUNA";
        }

        java.util.Set<Throwable> visitadas =
                java.util.Collections.newSetFromMap(
                        new java.util.IdentityHashMap<
                                Throwable, Boolean>()
                );

        StringBuilder tipos = new StringBuilder();

        Throwable actual = excepcion;
        int profundidad = 0;

        while (actual != null
                && profundidad < 32
                && visitadas.add(actual)) {

            if (tipos.length() > 0) {
                tipos.append(" -> ");
            }

            tipos.append(
                    actual.getClass().getSimpleName()
            );

            actual = actual.getCause();
            profundidad++;
        }

        return tipos.toString();
    }

    // ======================================================
    // B2-07 — RESPONSE STATUS EXPLICITO HTTP 409
    //
    // PRUEBA DE CARACTERIZACION, NO DE ACEPTACION.
    //
    // No presupone HTTP 409, 500 ni otro estado.
    // No exige JSON contractual.
    // No convierte excepciones propagadas en HTTP.
    // ======================================================

    @Test
    void b207EstadoExplicito409Caracterizacion()
            throws Exception {

        final String caso = "B2-07";

        final String marcador =
                "DIAGNOSTICO_SINTETICO_NO_REAL";

        org.springframework.web.server.ResponseStatusException
                excepcionEsperada =
                new org.springframework.web.server
                        .ResponseStatusException(
                                org.springframework.http
                                        .HttpStatus.CONFLICT,
                                marcador
                        );

        // La excepcion debe proceder del servicio
        // simulado, no de un error de configuracion.

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenThrow(excepcionEsperada);

        MvcResult resultado = null;
        Exception propagada = null;

        // Capturar solamente errores de MockMvc.perform.
        // Los fallos de asercion permanecen como defectos
        // reales de la prueba.

        try {

            resultado = mockMvc.perform(
                    get("/api/v1/conciliaciones/41")
                            .accept(MediaType.APPLICATION_JSON)
            ).andReturn();

        } catch (Exception error) {

            propagada = error;
        }

        // ==================================================
        // VALIDACION OBLIGATORIA DEL ESCENARIO
        // ==================================================

        verify(servicioConsulta, times(1))
                .obtenerConciliacion(41L);

        verifyNoMoreInteractions(servicioConsulta);

        // ==================================================
        // RAMA A: EXCEPCION PROPAGADA
        // ==================================================

        if (propagada != null) {

            assertTrue(
                    b207ContieneInstancia(
                            propagada,
                            excepcionEsperada
                    ),
                    "DEFECTO_ESCENARIO B2-07: "
                    + "la excepcion propagada no contiene "
                    + "la ResponseStatusException sintetica. "
                    + "Tipos: "
                    + b207TiposExcepcion(propagada)
            );

            System.out.printf(
                    "B2B | caso=%s "
                    + "| resultado=EXCEPCION_PROPAGADA "
                    + "| http=SIN_RESPUESTA "
                    + "| contentType=NO_DISPONIBLE "
                    + "| json=NO_DISPONIBLE "
                    + "| excepcionResuelta=NO_DISPONIBLE "
                    + "| excepciones=%s "
                    + "| marcadorVisible=NO_EVALUABLE "
                    + "| servicioInvocado=SI%n",
                    caso,
                    b207TiposExcepcion(propagada)
            );

            return;
        }

        // ==================================================
        // RAMA B: RESPUESTA HTTP DISPONIBLE
        // ==================================================

        assertNotNull(
                resultado,
                "DEFECTO_ESCENARIO B2-07: "
                + "no existe resultado ni excepcion propagada"
        );

        org.springframework.web.method.HandlerMethod manejador =
                assertInstanceOf(
                        org.springframework.web.method
                                .HandlerMethod.class,
                        resultado.getHandler(),
                        "DEFECTO_ESCENARIO B2-07: "
                        + "no se identifico el controlador"
                );

        assertEquals(
                ConciliacionController.class,
                manejador.getBeanType(),
                "DEFECTO_ESCENARIO B2-07: "
                + "la solicitud llego a otro controlador"
        );

        Exception resuelta =
                resultado.getResolvedException();

        // Si Spring registra una excepcion resuelta,
        // debe corresponder a la excepcion sintetica
        // o contener esa misma instancia como causa.

        if (resuelta != null) {

            assertTrue(
                    b207ContieneInstancia(
                            resuelta,
                            excepcionEsperada
                    ),
                    "DEFECTO_ESCENARIO B2-07: "
                    + "se resolvio una excepcion ajena. "
                    + "Tipos: "
                    + b207TiposExcepcion(resuelta)
            );
        }

        int httpObservado =
                resultado.getResponse().getStatus();

        String contentType =
                resultado.getResponse().getContentType();

        // Un fallo de lectura del cuerpo es un defecto
        // tecnico de prueba, no un resultado observacional.

        String cuerpo = resultado.getResponse()
                .getContentAsString(
                        StandardCharsets.UTF_8
                );

        String camposJson;

        if (cuerpo.isBlank()) {

            camposJson = "AUSENTE";

        } else {

            try {

                Object raiz = JsonPath.read(cuerpo, "$");

                if (raiz instanceof Map<?, ?> mapa) {

                    camposJson = mapa.keySet()
                            .stream()
                            .map(String::valueOf)
                            .sorted()
                            .collect(
                                    java.util.stream.Collectors
                                            .joining(",")
                            );

                    if (camposJson.isEmpty()) {
                        camposJson = "OBJETO_SIN_CAMPOS";
                    }

                } else {

                    camposJson = "JSON_NO_OBJETO";
                }

            } catch (RuntimeException error) {

                camposJson = "NO_JSON";
            }
        }

        boolean marcadorVisible =
                cuerpo.contains(marcador);

        System.out.printf(
                "B2B | caso=%s "
                + "| resultado=RESPUESTA_HTTP "
                + "| http=%d "
                + "| contentType=%s "
                + "| json=%s "
                + "| excepcionResuelta=%s "
                + "| marcadorVisible=%s "
                + "| servicioInvocado=SI%n",
                caso,
                httpObservado,
                contentType == null
                        ? "AUSENTE"
                        : contentType,
                camposJson,
                b207TiposExcepcion(resuelta),
                marcadorVisible
        );

        // La presencia del marcador es un hallazgo
        // de seguridad que requiere evaluacion.
        // No se altera el resultado HTTP observado.

        if (marcadorVisible) {

            System.out.println(
                    "B2B | HALLAZGO_SEGURIDAD "
                    + "| marcador sintetico visible "
                    + "| requiere revision antes de avanzar"
            );
        }

        // No se exige un HTTP especifico.
        // No se exige el contrato JSON de cinco campos.
        // El resultado observado sera evaluado despues.
    }
    // END E07.4.5.4.3B2B
}
