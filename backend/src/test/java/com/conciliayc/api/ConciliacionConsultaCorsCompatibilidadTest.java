package com.conciliayc.api;

import com.conciliayc.application.ServicioConsultaConciliacion;
import com.conciliayc.config.CorsLocalConfiguration;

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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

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
// E07.4.5.4.3C.1 — COMPATIBILIDAD CORS GET
//
// C1-01: origen permitido y respuesta 503 contractual.
// C1-02: origen rechazado y servicio no invocado.
//
// Configuracion CORS REAL de produccion.
// No utiliza SpringBootTest ni servidor HTTP real.
// No utiliza Oracle, JPA ni JDBC real.
// ==========================================================

@WebMvcTest(
        controllers = ConciliacionController.class,
        properties = {
                "spring.main.web-application-type=servlet",
                "CORS_ORIGIN=http://localhost:4200"
        }
)
@Import({
        ConciliacionResponseMapper.class,
        CorsLocalConfiguration.class
})
class ConciliacionConsultaCorsCompatibilidadTest {

    private static final String BASE =
            "/api/v1/conciliaciones";

    private static final String ORIGEN_PERMITIDO =
            "http://localhost:4200";

    private static final String ORIGEN_RECHAZADO =
            "https://origen-no-autorizado.example";

    private static final String MARCADOR_INTERNO =
            "SECRETO_SINTETICO_CORS_C1_NO_REAL";

    private static final String CODIGO_503 =
            "HTTP_PERSISTENCIA_NO_DISPONIBLE";

    private static final String MENSAJE_503 =
            "El servicio de consulta no está disponible temporalmente.";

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
    // VERIFICACION DEL CONTEXTO Y AISLAMIENTO
    // ======================================================

    @BeforeEach
    void verificarContexto() {

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionController.class
                ).length,
                "Debe existir el controlador GET real"
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionConsultaExceptionHandler.class
                ).length,
                "Debe existir el advice GET real"
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionCargaExceptionHandler.class
                ).length,
                "Debe existir el advice API-01"
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        CorsLocalConfiguration.class
                ).length,
                "Debe cargarse CorsLocalConfiguration real"
        );

        assertInstanceOf(
                WebMvcConfigurer.class,
                contexto.getBean(CorsLocalConfiguration.class),
                "La configuracion debe implementar WebMvcConfigurer"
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
                "No debe existir gestor transaccional"
        );

        assertTrue(
                mockingDetails(servicioConsulta).isMock(),
                "El servicio debe estar simulado con Mockito"
        );

        assertSame(
                servicioConsulta,
                contexto.getBean(
                        ServicioConsultaConciliacion.class
                )
        );
    }

    // ======================================================
    // HELPER: CONTRATO JSON DE ERROR 503
    // ======================================================

    private static void verificarJson503(
            MvcResult resultado
    ) throws Exception {

        assertEquals(
                503,
                resultado.getResponse().getStatus(),
                "La indisponibilidad debe producir HTTP 503"
        );

        String contentType =
                resultado.getResponse().getContentType();

        assertNotNull(
                contentType,
                "Content-Type ausente"
        );

        assertTrue(
                contentType.toLowerCase(Locale.ROOT)
                        .startsWith("application/json"),
                "La respuesta debe ser JSON"
        );

        String cuerpo = resultado.getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertFalse(
                cuerpo.isBlank(),
                "El JSON contractual no puede estar vacio"
        );

        Object raiz = JsonPath.read(cuerpo, "$");

        Map<?, ?> json = assertInstanceOf(
                Map.class,
                raiz,
                "La raiz JSON debe ser un objeto"
        );

        assertEquals(
                CAMPOS_ERROR,
                json.keySet(),
                "Deben existir exactamente cinco campos"
        );

        assertEquals(
                CODIGO_503,
                json.get("codigo"),
                "Codigo publico incorrecto"
        );

        assertEquals(
                MENSAJE_503,
                json.get("mensaje"),
                "Mensaje publico incorrecto"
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
                "El UUID debe utilizar formato canonico"
        );

        UUID uuid = assertDoesNotThrow(
                () -> UUID.fromString(traceId),
                "UUID invalido"
        );

        assertEquals(
                uuid.toString(),
                traceId,
                "Representacion UUID no canonica"
        );

        List<?> detalles = assertInstanceOf(
                List.class,
                json.get("detalles"),
                "detalles debe ser un arreglo"
        );

        assertTrue(
                detalles.isEmpty(),
                "No se esperan detalles adicionales"
        );

        assertFalse(
                cuerpo.contains(MARCADOR_INTERNO),
                "Se expuso el diagnostico sintetico"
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
                    "Informacion interna expuesta: " + prohibido
            );
        }
    }

    // ======================================================
    // C1-01 / GET-ERR-11
    //
    // Origen Angular autorizado.
    // Error de persistencia simulado.
    // El JSON debe ser legible mediante CORS.
    // ======================================================

    @Test
    void c101OrigenPermitidoConserva503YContratoCors()
            throws Exception {

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenThrow(
                        new DataAccessResourceFailureException(
                                MARCADOR_INTERNO
                        )
                );

        MvcResult resultado = mockMvc.perform(
                get(BASE + "/41")
                        .header(
                                HttpHeaders.ORIGIN,
                                ORIGEN_PERMITIDO
                        )
                        .accept(MediaType.APPLICATION_JSON)
        ).andReturn();

        HandlerMethod manejador = assertInstanceOf(
                HandlerMethod.class,
                resultado.getHandler(),
                "La solicitud debe llegar al controlador GET"
        );

        assertEquals(
                ConciliacionController.class,
                manejador.getBeanType(),
                "Controlador GET incorrecto"
        );

        assertInstanceOf(
                DataAccessResourceFailureException.class,
                resultado.getResolvedException(),
                "Debe resolverse el fallo de persistencia simulado"
        );

        verificarJson503(resultado);

        assertEquals(
                ORIGEN_PERMITIDO,
                resultado.getResponse().getHeader(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN
                ),
                "El origen Angular debe estar autorizado"
        );

        assertNotEquals(
                "true",
                resultado.getResponse().getHeader(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS
                ),
                "No deben habilitarse credenciales CORS"
        );

        verify(servicioConsulta, times(1))
                .obtenerConciliacion(41L);

        verifyNoMoreInteractions(servicioConsulta);

        System.out.println(
                "C1 | caso=C1-01"
                + " | resultado=RESPUESTA_HTTP"
                + " | http=503"
                + " | origen=PERMITIDO"
                + " | allowOrigin=CORRECTO"
                + " | codigo=HTTP_PERSISTENCIA_NO_DISPONIBLE"
                + " | campos=5"
                + " | servicio=INVOCADO_1"
                + " | contrato=OK"
        );
    }

    // ======================================================
    // C1-02 / GET-ERR-12
    //
    // Origen no autorizado.
    // Rechazo efectivo por CORS antes de invocar
    // ServicioConsultaConciliacion.
    //
    // No se exige JSON contractual en un rechazo CORS.
    // ======================================================

    @Test
    void c102OrigenNoPermitidoEsRechazadoAntesDelServicio()
            throws Exception {

        MvcResult resultado = mockMvc.perform(
                get(BASE + "/41")
                        .header(
                                HttpHeaders.ORIGIN,
                                ORIGEN_RECHAZADO
                        )
                        .accept(MediaType.APPLICATION_JSON)
        ).andReturn();

        assertEquals(
                403,
                resultado.getResponse().getStatus(),
                "El origen no autorizado debe recibir HTTP 403"
        );

        assertNull(
                resultado.getResponse().getHeader(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN
                ),
                "No debe concederse autorizacion CORS"
        );

        assertNotEquals(
                "true",
                resultado.getResponse().getHeader(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS
                ),
                "No deben habilitarse credenciales"
        );

        verifyNoInteractions(servicioConsulta);

        System.out.println(
                "C1 | caso=C1-02"
                + " | resultado=RESPUESTA_HTTP"
                + " | http=403"
                + " | origen=RECHAZADO"
                + " | allowOrigin=AUSENTE"
                + " | servicio=NO_INVOCADO"
                + " | contrato=OK"
        );
    }
    // BEGIN E07.4.5.4.3C2

    // ======================================================
    // C.2 — FIXTURES REALES DE LOS RECORDS DE LECTURA
    //
    // Los tipos se obtienen del contrato Java existente.
    // No se crean DTO alternativos ni mocks de records.
    // ======================================================

    private static Map<String, Object> c2Campos(
            Object... pares
    ) {
        assertEquals(
                0,
                pares.length % 2,
                "C2: los campos deben venir en pares"
        );

        Map<String, Object> valores =
                new java.util.LinkedHashMap<>();

        for (int i = 0; i < pares.length; i += 2) {
            valores.put(
                    (String) pares[i],
                    pares[i + 1]
            );
        }

        return valores;
    }

    private static Object c2CrearRecord(
            Class<?> tipo,
            Map<String, Object> valores
    ) throws Exception {

        assertTrue(
                tipo.isRecord(),
                "C2: se esperaba un record real: "
                        + tipo.getName()
        );

        java.lang.reflect.RecordComponent[] componentes =
                tipo.getRecordComponents();

        Set<String> nombres = new java.util.HashSet<>();

        Class<?>[] tipos =
                new Class<?>[componentes.length];

        Object[] argumentos =
                new Object[componentes.length];

        for (int i = 0; i < componentes.length; i++) {

            String nombre = componentes[i].getName();

            nombres.add(nombre);
            tipos[i] = componentes[i].getType();

            assertTrue(
                    valores.containsKey(nombre),
                    "C2: falta componente real "
                            + tipo.getSimpleName()
                            + "." + nombre
            );

            argumentos[i] = valores.get(nombre);
        }

        assertEquals(
                nombres,
                valores.keySet(),
                "C2: los campos del fixture no coinciden "
                        + "con los del record real"
        );

        java.lang.reflect.Constructor<?> constructor =
                tipo.getDeclaredConstructor(tipos);

        return constructor.newInstance(argumentos);
    }

    private static Class<?> c2TipoResultadoLectura(
            Class<?> tipoPagina
    ) {

        assertTrue(
                tipoPagina.isRecord(),
                "C2: pagina debe ser record"
        );

        for (java.lang.reflect.RecordComponent componente :
                tipoPagina.getRecordComponents()) {

            if ("items".equals(componente.getName())) {

                java.lang.reflect.Type generico =
                        componente.getGenericType();

                java.lang.reflect.ParameterizedType parametrizado =
                        assertInstanceOf(
                                java.lang.reflect.ParameterizedType.class,
                                generico,
                                "C2: items debe ser List parametrizada"
                        );

                return assertInstanceOf(
                        Class.class,
                        parametrizado.getActualTypeArguments()[0],
                        "C2: tipo de item no identificado"
                );
            }
        }

        throw new AssertionError(
            "C2: componente items inexistente"
        );
    }

    private static Class<?> c2TipoRegistroLectura(
            Class<?> tipoResultado
    ) {

        for (java.lang.reflect.RecordComponent componente :
                tipoResultado.getRecordComponents()) {

            if ("a".equals(componente.getName())) {
                return componente.getType();
            }
        }

        throw new AssertionError(
            "C2: componente a inexistente"
        );
    }

    // ======================================================
    // C.2 — HELPER DE RESPUESTA HTTP 200 CON CORS REAL
    // ======================================================

    private static Map<?, ?> c2Json200(
            MvcResult resultado
    ) throws Exception {

        assertEquals(
                200,
                resultado.getResponse().getStatus(),
                "C2: HTTP 200 obligatorio"
        );

        assertNull(
                resultado.getResolvedException(),
                "C2: un GET exitoso no debe resolver errores"
        );

        assertEquals(
                ORIGEN_PERMITIDO,
                resultado.getResponse().getHeader(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN
                ),
                "C2: cabecera CORS incorrecta"
        );

        assertNotEquals(
                "true",
                resultado.getResponse().getHeader(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS
                ),
                "C2: credenciales CORS no autorizadas"
        );

        String contentType =
                resultado.getResponse().getContentType();

        assertNotNull(
                contentType,
                "C2: Content-Type ausente"
        );

        assertTrue(
                contentType.toLowerCase(Locale.ROOT)
                        .startsWith("application/json"),
                "C2: respuesta no JSON"
        );

        String cuerpo = resultado.getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertFalse(
                cuerpo.isBlank(),
                "C2: respuesta vacia"
        );

        Map<?, ?> json = assertInstanceOf(
                Map.class,
                JsonPath.read(cuerpo, "$"),
                "C2: la raiz debe ser objeto JSON"
        );

        assertFalse(
                json.containsKey("codigo"),
                "C2: se devolvio un error en lugar del DTO"
        );

        return json;
    }

    // ======================================================
    // C2-01 — API-02: DETALLE EXITOSO HTTP 200
    // ======================================================

    @Test
    void c201Api02ConservaDetalle200ConCors()
            throws Exception {

        java.util.EnumMap<
                com.conciliayc.domain.model.TipoResultado, Long
        > conteos =
                new java.util.EnumMap<>(
                        com.conciliayc.domain.model.TipoResultado.class
                );

        for (com.conciliayc.domain.model.TipoResultado tipo :
                com.conciliayc.domain.model.TipoResultado.values()) {

            conteos.put(tipo, 0L);
        }

        conteos.put(
                com.conciliayc.domain.model.TipoResultado.COINCIDENTE,
                2L
        );

        conteos.put(
                com.conciliayc.domain.model.TipoResultado.DISCREPANTE,
                2L
        );

        conteos.put(
                com.conciliayc.domain.model.TipoResultado.SOLO_A,
                1L
        );

        conteos.put(
                com.conciliayc.domain.model.TipoResultado.SOLO_B,
                1L
        );

        Class<?> tipoDetalle =
                ServicioConsultaConciliacion.class
                        .getMethod(
                                "obtenerConciliacion",
                                long.class
                        )
                        .getReturnType();

        Object detalle = c2CrearRecord(
                tipoDetalle,
                c2Campos(
                        "id", 41L,
                        "creadaEn",
                        java.time.LocalDateTime.of(
                                2026, 11, 8, 15, 42, 7
                        ),
                        "nombreA", "archivo_a.csv",
                        "nombreB", "archivo_b.csv",
                        "hashA", "a".repeat(64),
                        "hashB", "b".repeat(64),
                        "filasA", 5,
                        "filasB", 5,
                        "versionReglas", "C01-RN-1.0",
                        "totalResultados", 6L,
                        "conteos", conteos
                )
        );

        doReturn(detalle)
                .when(servicioConsulta)
                .obtenerConciliacion(41L);

        MvcResult resultado = mockMvc.perform(
                get(BASE + "/41")
                        .header(
                                HttpHeaders.ORIGIN,
                                ORIGEN_PERMITIDO
                        )
                        .accept(MediaType.APPLICATION_JSON)
        ).andReturn();

        Map<?, ?> json = c2Json200(resultado);

        assertEquals(
                Set.of(
                        "id",
                        "creadaEn",
                        "nombreA",
                        "nombreB",
                        "hashA",
                        "hashB",
                        "filasA",
                        "filasB",
                        "versionReglas",
                        "totalResultados",
                        "conteos"
                ),
                json.keySet()
        );

        assertEquals(
                41L,
                ((Number) json.get("id")).longValue()
        );

        assertEquals(
                "2026-11-08T15:42:07Z",
                json.get("creadaEn")
        );

        assertEquals(
                "archivo_a.csv",
                json.get("nombreA")
        );

        assertEquals(
                "archivo_b.csv",
                json.get("nombreB")
        );

        assertEquals(
                "a".repeat(64),
                json.get("hashA")
        );

        assertEquals(
                "b".repeat(64),
                json.get("hashB")
        );

        assertEquals(
                5,
                ((Number) json.get("filasA")).intValue()
        );

        assertEquals(
                5,
                ((Number) json.get("filasB")).intValue()
        );

        assertEquals(
                "C01-RN-1.0",
                json.get("versionReglas")
        );

        assertEquals(
                6L,
                ((Number) json.get("totalResultados")).longValue()
        );

        Map<?, ?> conteosJson = assertInstanceOf(
                Map.class,
                json.get("conteos")
        );

        assertEquals(
                8,
                conteosJson.size()
        );

        long suma = 0L;

        for (com.conciliayc.domain.model.TipoResultado tipo :
                com.conciliayc.domain.model.TipoResultado.values()) {

            long valor = ((Number) conteosJson.get(
                    tipo.name()
            )).longValue();

            assertEquals(
                    conteos.get(tipo).longValue(),
                    valor,
                    "C2-01: conteo incorrecto " + tipo.name()
            );

            suma += valor;
        }

        assertEquals(6L, suma);

        verify(servicioConsulta, times(1))
                .obtenerConciliacion(41L);

        verifyNoMoreInteractions(servicioConsulta);

        System.out.println(
                "C2 | caso=C2-01"
                + " | api=API02"
                + " | http=200"
                + " | detalle=OK"
                + " | conteos=8"
                + " | cors=OK"
                + " | contrato=OK"
        );
    }

    // ======================================================
    // C2-02 — API-03: PAGINA EXITOSA HTTP 200
    //
    // Dos resultados unilaterales.
    // Los identificadores internos no son publicos.
    // ======================================================

    @Test
    void c202Api03ConservaPagina200ConCors()
            throws Exception {

        java.lang.reflect.Method metodoPagina =
                ServicioConsultaConciliacion.class
                        .getMethod(
                                "consultarResultados",
                                long.class,
                                com.conciliayc.domain.model
                                        .TipoResultado.class,
                                Integer.class,
                                Integer.class
                        );

        Class<?> tipoPagina =
                metodoPagina.getReturnType();

        Class<?> tipoResultado =
                c2TipoResultadoLectura(tipoPagina);

        Class<?> tipoRegistro =
                c2TipoRegistroLectura(tipoResultado);

        Object registroA = c2CrearRecord(
                tipoRegistro,
                c2Campos(
                        "id", 101L,
                        "fuente", "A",
                        "numeroLinea", 3,
                        "textoOriginal",
                        "ENV-0100,2026-10-01,1,ENTREGADO",
                        "referenciaEnvio", "ENV-0100",
                        "fechaRegistro",
                        java.time.LocalDate.of(
                                2026, 10, 1
                        ),
                        "unidades", 1,
                        "estado", "ENTREGADO",
                        "valido", "S",
                        "codigoError", null
                )
        );

        Object registroB = c2CrearRecord(
                tipoRegistro,
                c2Campos(
                        "id", 102L,
                        "fuente", "B",
                        "numeroLinea", 4,
                        "textoOriginal",
                        "ENV-0101,2026-10-02,1,ENTREGADO",
                        "referenciaEnvio", "ENV-0101",
                        "fechaRegistro",
                        java.time.LocalDate.of(
                                2026, 10, 2
                        ),
                        "unidades", 1,
                        "estado", "ENTREGADO",
                        "valido", "S",
                        "codigoError", null
                )
        );

        Object soloA = c2CrearRecord(
                tipoResultado,
                c2Campos(
                        "id", 201L,
                        "tipo",
                        com.conciliayc.domain.model
                                .TipoResultado.SOLO_A,
                        "referenciaEnvio", "ENV-0100",
                        "filaA", 3,
                        "filaB", null,
                        "camposDiferentes", "",
                        "motivo", null,
                        "a", registroA,
                        "b", null
                )
        );

        Object soloB = c2CrearRecord(
                tipoResultado,
                c2Campos(
                        "id", 202L,
                        "tipo",
                        com.conciliayc.domain.model
                                .TipoResultado.SOLO_B,
                        "referenciaEnvio", "ENV-0101",
                        "filaA", null,
                        "filaB", 4,
                        "camposDiferentes", "",
                        "motivo", null,
                        "a", null,
                        "b", registroB
                )
        );

        Object pagina = c2CrearRecord(
                tipoPagina,
                c2Campos(
                        "items", List.of(soloA, soloB),
                        "pagina", 0,
                        "tamanio", 20,
                        "totalElementos", 2L,
                        "totalPaginas", 1
                )
        );

        doReturn(pagina)
                .when(servicioConsulta)
                .consultarResultados(
                        eq(41L),
                        isNull(),
                        isNull(),
                        isNull()
                );

        MvcResult resultado = mockMvc.perform(
                get(BASE + "/41/resultados")
                        .header(
                                HttpHeaders.ORIGIN,
                                ORIGEN_PERMITIDO
                        )
                        .accept(MediaType.APPLICATION_JSON)
        ).andReturn();

        Map<?, ?> json = c2Json200(resultado);

        assertEquals(
                Set.of(
                        "items",
                        "pagina",
                        "tamanio",
                        "totalElementos",
                        "totalPaginas"
                ),
                json.keySet()
        );

        assertEquals(
                0,
                ((Number) json.get("pagina")).intValue()
        );

        assertEquals(
                20,
                ((Number) json.get("tamanio")).intValue()
        );

        assertEquals(
                2L,
                ((Number) json.get("totalElementos")).longValue()
        );

        assertEquals(
                1,
                ((Number) json.get("totalPaginas")).intValue()
        );

        List<?> items = assertInstanceOf(
                List.class,
                json.get("items")
        );

        assertEquals(2, items.size());

        Map<?, ?> itemA = assertInstanceOf(
                Map.class,
                items.get(0)
        );

        Map<?, ?> itemB = assertInstanceOf(
                Map.class,
                items.get(1)
        );

        assertEquals(
                "SOLO_A",
                itemA.get("tipo")
        );

        assertEquals(
                "ENV-0100",
                itemA.get("referenciaEnvio")
        );

        assertEquals(
                3,
                ((Number) itemA.get("filaA")).intValue()
        );

        assertNull(itemA.get("filaB"));
        assertNull(itemA.get("b"));

        Map<?, ?> ladoA = assertInstanceOf(
                Map.class,
                itemA.get("a")
        );

        assertEquals(
                "2026-10-01",
                ladoA.get("fechaRegistro")
        );

        assertEquals(
                1,
                ((Number) ladoA.get("unidades")).intValue()
        );

        assertEquals(
                "ENTREGADO",
                ladoA.get("estado")
        );

        assertEquals(
                "SOLO_B",
                itemB.get("tipo")
        );

        assertEquals(
                "ENV-0101",
                itemB.get("referenciaEnvio")
        );

        assertNull(itemB.get("filaA"));

        assertEquals(
                4,
                ((Number) itemB.get("filaB")).intValue()
        );

        assertNull(itemB.get("a"));

        Map<?, ?> ladoB = assertInstanceOf(
                Map.class,
                itemB.get("b")
        );

        assertEquals(
                "2026-10-02",
                ladoB.get("fechaRegistro")
        );

        assertEquals(
                1,
                ((Number) ladoB.get("unidades")).intValue()
        );

        assertEquals(
                "ENTREGADO",
                ladoB.get("estado")
        );

        for (Map<?, ?> item :
                List.of(itemA, itemB)) {

            assertEquals(
                    Set.of(
                            "tipo",
                            "referenciaEnvio",
                            "filaA",
                            "filaB",
                            "camposDiferentes",
                            "motivo",
                            "a",
                            "b"
                    ),
                    item.keySet()
            );

            assertFalse(
                    item.containsKey("id"),
                    "C2-02: ID interno de resultado expuesto"
            );

            List<?> diferentes = assertInstanceOf(
                    List.class,
                    item.get("camposDiferentes")
            );

            assertTrue(
                    diferentes.isEmpty(),
                    "C2-02: camposDiferentes inesperados"
            );

            assertNull(item.get("motivo"));
        }

        assertFalse(
                ladoA.containsKey("id"),
                "C2-02: ID interno de registro A expuesto"
        );

        assertFalse(
                ladoB.containsKey("id"),
                "C2-02: ID interno de registro B expuesto"
        );

        verify(servicioConsulta, times(1))
                .consultarResultados(
                        eq(41L),
                        isNull(),
                        isNull(),
                        isNull()
                );

        verifyNoMoreInteractions(servicioConsulta);

        System.out.println(
                "C2 | caso=C2-02"
                + " | api=API03"
                + " | http=200"
                + " | items=2"
                + " | asociaciones=SOLO_A,SOLO_B"
                + " | paginacion=OK"
                + " | cors=OK"
                + " | contrato=OK"
        );
    }

    // END E07.4.5.4.3C2
}
