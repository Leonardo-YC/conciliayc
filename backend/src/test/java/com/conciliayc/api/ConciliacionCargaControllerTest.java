package com.conciliayc.api;

import com.conciliayc.api.dto.CrearConciliacionResponse;
import com.conciliayc.application.DetalleConciliacionLectura;
import com.conciliayc.application.PaginaResultadosLectura;
import com.conciliayc.application.ResumenConciliacionPersistida;
import com.conciliayc.application.ServicioConciliacion;
import com.conciliayc.application.ServicioConsultaConciliacion;
import com.conciliayc.domain.csv.ExcepcionGlobalCsv;
import com.conciliayc.domain.csv.ExcepcionGlobalCsv.Motivo;
import com.conciliayc.domain.model.TipoResultado;

import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManagerFactory;
import jakarta.servlet.MultipartConfigElement;

import javax.sql.DataSource;

import org.apache.catalina.connector.Connector;
import org.apache.coyote.AbstractProtocol;

import org.hibernate.exception.JDBCConnectionException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.origin.Origin;
import org.springframework.boot.origin.OriginLookup;
import org.springframework.boot.origin.TextResourceOrigin;
import org.springframework.boot.servlet.autoconfigure.MultipartProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.tomcat.TomcatWebServer;
import org.springframework.boot.web.server.autoconfigure.ServerProperties;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Environment;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessResourceUsageException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.MediaType;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = {
                ConciliacionCargaController.class,
                ConciliacionController.class
        },
        properties = "spring.main.web-application-type=servlet"
)
@Import(ConciliacionResponseMapper.class)
class ConciliacionCargaControllerTest {

    private static final String RUTA =
            "/api/v1/conciliaciones";

    private static final String VERSION =
            "C01-RN-1.0";

    private static final byte[] BYTES_A =
            "contenido-sintetico-a".getBytes(StandardCharsets.UTF_8);

    private static final byte[] BYTES_B =
            "contenido-sintetico-b".getBytes(StandardCharsets.UTF_8);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext contexto;

    @Autowired
    private ConciliacionResponseMapper mapper;

    @MockitoBean
    private ServicioConciliacion servicioConciliacion;

    @MockitoBean
    private ServicioConsultaConciliacion servicioConsulta;

    // ======================================================
    // FIXTURES
    // ======================================================

    private static EnumMap<TipoResultado, Long> conteos() {
        EnumMap<TipoResultado, Long> resultado =
                new EnumMap<>(TipoResultado.class);

        for (TipoResultado tipo : TipoResultado.values()) {
            resultado.put(tipo, 0L);
        }

        resultado.put(TipoResultado.COINCIDENTE, 2L);
        resultado.put(TipoResultado.DISCREPANTE, 2L);
        resultado.put(TipoResultado.SOLO_A, 1L);
        resultado.put(TipoResultado.SOLO_B, 1L);

        return resultado;
    }

    private static ResumenConciliacionPersistida resumen() {
        return new ResumenConciliacionPersistida(
                41L,
                5,
                5,
                conteos()
        );
    }

    private static MockMultipartFile archivoA() {
        return new MockMultipartFile(
                "archivoA",
                "archivo_a.csv",
                "text/csv",
                BYTES_A
        );
    }

    private static MockMultipartFile archivoB() {
        return new MockMultipartFile(
                "archivoB",
                "archivo_b.csv",
                "text/csv",
                BYTES_B
        );
    }

    private ResultActions postValido() throws Exception {
        return mockMvc.perform(
                multipart(RUTA)
                        .file(archivoA())
                        .file(archivoB())
                        .accept(MediaType.APPLICATION_JSON)
        );
    }

    private void simularErrorDeServicio(
            RuntimeException excepcion
    ) {
        when(servicioConciliacion.ejecutar(
                anyString(),
                any(byte[].class),
                anyString(),
                any(byte[].class)
        )).thenThrow(excepcion);
    }

    private String comprobarError(
            ResultActions acciones,
            int estado,
            String codigo,
            String mensaje
    ) throws Exception {

        MvcResult resultado = acciones
                .andExpect(status().is(estado))
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$", aMapWithSize(5)))
                .andExpect(jsonPath("$.codigo").value(codigo))
                .andExpect(jsonPath("$.mensaje").value(mensaje))
                .andExpect(jsonPath("$.fecha").isString())
                .andExpect(jsonPath("$.traceId").isString())
                .andExpect(jsonPath("$.detalles").isArray())
                .andExpect(jsonPath("$.detalles").isEmpty())
                .andReturn();

        String cuerpo = resultado.getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        String fecha = JsonPath.read(cuerpo, "$.fecha");
        String traceId = JsonPath.read(cuerpo, "$.traceId");

        assertDoesNotThrow(() -> Instant.parse(fecha));
        assertDoesNotThrow(() -> UUID.fromString(traceId));

        assertFalse(cuerpo.contains("SECRETO_INTERNO"));
        assertFalse(cuerpo.contains("ORA-"));
        assertFalse(cuerpo.contains("java.lang."));

        return traceId;
    }

    // ======================================================
    // 1. CONTEXTO MVC REAL
    // ======================================================

    @Test
    void debeRegistrarControladoresMapperYAdviceReales() {
        assertNotNull(contexto.getBean(
                ConciliacionCargaController.class
        ));

        assertNotNull(contexto.getBean(
                ConciliacionController.class
        ));

        assertNotNull(contexto.getBean(
                ConciliacionCargaExceptionHandler.class
        ));

        assertNotNull(contexto.getBean(
                ConciliacionResponseMapper.class
        ));

        assertEquals(
                1,
                contexto.getBeansOfType(
                        ConciliacionCargaExceptionHandler.class
                ).size()
        );
    }

    // ======================================================
    // 2. RESPUESTA HTTP 201
    // ======================================================

    @Test
    void debeCrearConciliacionYResponder201Completo()
            throws Exception {

        when(servicioConciliacion.ejecutar(
                eq("archivo_a.csv"),
                aryEq(BYTES_A),
                eq("archivo_b.csv"),
                aryEq(BYTES_B)
        )).thenReturn(resumen());

        when(servicioConciliacion.versionReglas())
                .thenReturn(VERSION);

        postValido()
                .andExpect(status().isCreated())
                .andExpect(header().string(
                        "Location",
                        "/api/v1/conciliaciones/41"
                ))
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$", aMapWithSize(6)))
                .andExpect(jsonPath("$.id").value(41))
                .andExpect(jsonPath("$.versionReglas")
                        .value(VERSION))
                .andExpect(jsonPath("$.filasA").value(5))
                .andExpect(jsonPath("$.filasB").value(5))
                .andExpect(jsonPath("$.totalResultados")
                        .value(6))
                .andExpect(jsonPath("$.conteos", aMapWithSize(8)))
                .andExpect(jsonPath("$.conteos.COINCIDENTE")
                        .value(2))
                .andExpect(jsonPath("$.conteos.DISCREPANTE")
                        .value(2))
                .andExpect(jsonPath("$.conteos.SOLO_A")
                        .value(1))
                .andExpect(jsonPath("$.conteos.SOLO_B")
                        .value(1))
                .andExpect(jsonPath("$.conteos.AMBIGUA_A")
                        .value(0))
                .andExpect(jsonPath("$.conteos.AMBIGUA_B")
                        .value(0))
                .andExpect(jsonPath("$.conteos.INVALIDO_A")
                        .value(0))
                .andExpect(jsonPath("$.conteos.INVALIDO_B")
                        .value(0));

        verify(servicioConciliacion, times(1)).ejecutar(
                eq("archivo_a.csv"),
                aryEq(BYTES_A),
                eq("archivo_b.csv"),
                aryEq(BYTES_B)
        );

        verify(servicioConciliacion, times(1))
                .versionReglas();

        verifyNoMoreInteractions(servicioConciliacion);
        verifyNoInteractions(servicioConsulta);
    }

    // ======================================================
    // 3. DTO Y MAPPER REALES
    // ======================================================

    @Test
    void debeMapearLosSeisCamposYConservarBalance() {
        ResumenConciliacionPersistida origen = resumen();

        CrearConciliacionResponse respuesta =
                mapper.mapear(origen, VERSION);

        assertEquals(41L, respuesta.id());
        assertEquals(VERSION, respuesta.versionReglas());
        assertEquals(5, respuesta.filasA());
        assertEquals(5, respuesta.filasB());
        assertEquals(6L, respuesta.totalResultados());

        assertEquals(8, respuesta.conteos().size());

        for (TipoResultado tipo : TipoResultado.values()) {
            assertEquals(
                    origen.cantidadesPorTipo().get(tipo),
                    respuesta.conteos().get(tipo.name())
            );
        }

        long suma = respuesta.conteos()
                .values()
                .stream()
                .mapToLong(Long::longValue)
                .sum();

        assertEquals(respuesta.totalResultados(), suma);

        assertEquals(
                Long.valueOf(0L),
                respuesta.conteos().get("AMBIGUA_A")
        );

        assertEquals(
                Long.valueOf(0L),
                respuesta.conteos().get("INVALIDO_B")
        );
    }

    @Test
    void debeRealizarCopiaDefensivaDelDto() {
        Map<String, Long> origen = new LinkedHashMap<>();

        for (TipoResultado tipo : TipoResultado.values()) {
            origen.put(
                    tipo.name(),
                    conteos().get(tipo)
            );
        }

        CrearConciliacionResponse respuesta =
                new CrearConciliacionResponse(
                        41L,
                        VERSION,
                        5,
                        5,
                        6L,
                        origen
                );

        origen.put("COINCIDENTE", 999L);
        origen.clear();

        assertEquals(8, respuesta.conteos().size());
        assertEquals(
                Long.valueOf(2L),
                respuesta.conteos().get("COINCIDENTE")
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> respuesta.conteos().put(
                        "COINCIDENTE",
                        999L
                )
        );
    }

    // ======================================================
    // 4. DOCE MOTIVOS CSV
    // ======================================================

    private static Stream<Arguments> motivosCsv() {
        return Stream.of(
                Arguments.of(
                        Motivo.NOMBRE_AUSENTE,
                        400,
                        "CSV_NOMBRE_AUSENTE",
                        "El archivo debe tener un nombre."
                ),
                Arguments.of(
                        Motivo.NOMBRE_INVALIDO,
                        400,
                        "CSV_NOMBRE_INVALIDO",
                        "El nombre del archivo no es válido."
                ),
                Arguments.of(
                        Motivo.ARCHIVO_VACIO,
                        400,
                        "CSV_ARCHIVO_VACIO",
                        "El archivo está vacío."
                ),
                Arguments.of(
                        Motivo.TAMANIO_EXCEDIDO,
                        413,
                        "CSV_TAMANIO_EXCEDIDO",
                        "El archivo supera el tamaño permitido."
                ),
                Arguments.of(
                        Motivo.EXTENSION_INVALIDA,
                        415,
                        "CSV_EXTENSION_INVALIDA",
                        "El archivo debe tener extensión CSV."
                ),
                Arguments.of(
                        Motivo.UTF8_INVALIDO,
                        415,
                        "CSV_UTF8_INVALIDO",
                        "El archivo no contiene texto UTF-8 válido."
                ),
                Arguments.of(
                        Motivo.TEXTO_VACIO,
                        422,
                        "CSV_TEXTO_VACIO",
                        "El archivo no contiene texto procesable."
                ),
                Arguments.of(
                        Motivo.CARACTER_NUL,
                        422,
                        "CSV_CARACTER_NUL",
                        "El archivo contiene caracteres no permitidos."
                ),
                Arguments.of(
                        Motivo.ENCABEZADO_INVALIDO,
                        422,
                        "CSV_CABECERA_INVALIDA",
                        "La cabecera del archivo no cumple el formato requerido."
                ),
                Arguments.of(
                        Motivo.SALTO_LINEA_INVALIDO,
                        422,
                        "CSV_SALTO_LINEA_INVALIDO",
                        "El archivo contiene saltos de línea no admitidos."
                ),
                Arguments.of(
                        Motivo.SIN_FILAS_DATOS,
                        422,
                        "CSV_SIN_FILAS_DATOS",
                        "El archivo no contiene filas de datos."
                ),
                Arguments.of(
                        Motivo.EXCESO_FILAS,
                        422,
                        "CSV_EXCESO_FILAS",
                        "El archivo supera la cantidad máxima de filas permitida."
                )
        );
    }

    @ParameterizedTest(name = "{index}: {0}")
    @MethodSource("motivosCsv")
    void debeClasificarLosDoceMotivosCsv(
            Motivo motivo,
            int estado,
            String codigo,
            String mensaje
    ) throws Exception {

        simularErrorDeServicio(
                new ExcepcionGlobalCsv(
                        motivo,
                        "SECRETO_INTERNO ORA-00000"
                )
        );

        comprobarError(
                postValido(),
                estado,
                codigo,
                mensaje
        );

        verify(servicioConciliacion, times(1))
                .ejecutar(
                        anyString(),
                        any(byte[].class),
                        anyString(),
                        any(byte[].class)
                );

        verify(servicioConciliacion, never())
                .versionReglas();

        verifyNoInteractions(servicioConsulta);
    }

    // ======================================================
    // 5. PARTES MULTIPART AUSENTES
    // ======================================================

    @Test
    void debeResponder400CuandoFaltaArchivoA()
            throws Exception {

        comprobarError(
                mockMvc.perform(
                        multipart(RUTA)
                                .file(archivoB())
                                .accept(MediaType.APPLICATION_JSON)
                ),
                400,
                "HTTP_ARCHIVO_A_FALTANTE",
                "Falta la parte obligatoria archivoA."
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    @Test
    void debeResponder400CuandoFaltaArchivoB()
            throws Exception {

        comprobarError(
                mockMvc.perform(
                        multipart(RUTA)
                                .file(archivoA())
                                .accept(MediaType.APPLICATION_JSON)
                ),
                400,
                "HTTP_ARCHIVO_B_FALTANTE",
                "Falta la parte obligatoria archivoB."
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // 6. CONTENT-TYPE Y MULTIPART SIMULADO
    // ======================================================

    @Test
    void debeResponder415ParaContentTypeIncompatible()
            throws Exception {

        comprobarError(
                mockMvc.perform(
                        post(RUTA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                                .accept(MediaType.APPLICATION_JSON)
                ),
                415,
                "HTTP_TIPO_NO_ADMITIDO",
                "La solicitud debe utilizar multipart/form-data."
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    @Test
    void debeClasificarExcesoMultipartSimulado()
            throws Exception {

        simularErrorDeServicio(
                new MaxUploadSizeExceededException(1048576L)
        );

        comprobarError(
                postValido(),
                413,
                "HTTP_CARGA_EXCESIVA",
                "La solicitud supera el tamaño permitido."
        );

        // Se comprueba la clasificacion de Spring,
        // no el rechazo real del contenedor.
    }

    @Test
    void debeClasificarMultipartExceptionSimulada()
            throws Exception {

        simularErrorDeServicio(
                new MultipartException(
                        "SECRETO_INTERNO: multipart incorrecto"
                )
        );

        comprobarError(
                postValido(),
                400,
                "HTTP_MULTIPART_INVALIDO",
                "No se pudo procesar el formulario de archivos."
        );

        // No demuestra un cuerpo multipart real mal formado.
    }

    // ======================================================
    // 7. ERROR DE LECTURA DE MULTIPARTFILE
    // ======================================================

    @Test
    void debeResponder500AnteFalloDeLectura()
            throws Exception {

        MockMultipartFile archivoDefectuoso =
                new MockMultipartFile(
                        "archivoA",
                        "archivo_a.csv",
                        "text/csv",
                        BYTES_A
                ) {
                    @Override
                    public byte[] getBytes() throws IOException {
                        throw new IOException(
                                "SECRETO_INTERNO: lectura fallida"
                        );
                    }
                };

        comprobarError(
                mockMvc.perform(
                        multipart(RUTA)
                                .file(archivoDefectuoso)
                                .file(archivoB())
                                .accept(MediaType.APPLICATION_JSON)
                ),
                500,
                "HTTP_LECTURA_FALLIDA",
                "No se pudo procesar el archivo recibido."
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // 8. ORACLE: INDISPONIBILIDAD RECONOCIDA
    // ======================================================

    @Test
    void debeResponder503PorFalloJdbcReconocido()
            throws Exception {

        SQLException causa = new SQLException(
                "SECRETO_INTERNO: conexion Oracle",
                "08006"
        );

        simularErrorDeServicio(
                new CannotGetJdbcConnectionException(
                        "SECRETO_INTERNO",
                        causa
                )
        );

        comprobarError(
                postValido(),
                503,
                "SERVICIO_NO_DISPONIBLE",
                "El servicio no está disponible temporalmente."
        );
    }

    @Test
    void debeResponder503PorFalloHibernateReconocido()
            throws Exception {

        SQLException causa = new SQLException(
                "SECRETO_INTERNO",
                "08006"
        );

        simularErrorDeServicio(
                new JDBCConnectionException(
                        "SECRETO_INTERNO",
                        causa
                )
        );

        comprobarError(
                postValido(),
                503,
                "SERVICIO_NO_DISPONIBLE",
                "El servicio no está disponible temporalmente."
        );
    }

    @Test
    void debeResponder503PorRecursoConCausaJdbcReconocida()
            throws Exception {

        simularErrorDeServicio(
                new DataAccessResourceFailureException(
                        "SECRETO_INTERNO",
                        new SQLException(
                                "SECRETO_INTERNO",
                                "08006"
                        )
                )
        );

        comprobarError(
                postValido(),
                503,
                "SERVICIO_NO_DISPONIBLE",
                "El servicio no está disponible temporalmente."
        );
    }

    // ======================================================
    // 9. ORACLE: ERRORES QUE NO JUSTIFICAN 503
    // ======================================================

    private static Stream<Arguments> erroresNoDisponibilidad() {
        return Stream.of(
                Arguments.of(
                        "integridad",
                        new DataIntegrityViolationException(
                                "SECRETO_INTERNO"
                        )
                ),
                Arguments.of(
                        "sql_invalido",
                        new InvalidDataAccessResourceUsageException(
                                "SECRETO_INTERNO"
                        )
                ),
                Arguments.of(
                        "autenticacion",
                        new CannotGetJdbcConnectionException(
                                "SECRETO_INTERNO",
                                new SQLException(
                                        "SECRETO_INTERNO",
                                        "28000"
                                )
                        )
                ),
                Arguments.of(
                        "conexion_rechazada_ambigua",
                        new CannotGetJdbcConnectionException(
                                "SECRETO_INTERNO",
                                new SQLException(
                                        "SECRETO_INTERNO",
                                        "08004"
                                )
                        )
                ),
                Arguments.of(
                        "sql_sintaxis",
                        new DataAccessResourceFailureException(
                                "SECRETO_INTERNO",
                                new SQLException(
                                        "SECRETO_INTERNO",
                                        "42000"
                                )
                        )
                ),
                Arguments.of(
                        "recurso_sin_causa",
                        new DataAccessResourceFailureException(
                                "SECRETO_INTERNO"
                        )
                )
        );
    }

    @ParameterizedTest(name = "{index}: {0}")
    @MethodSource("erroresNoDisponibilidad")
    void debeMantener500SinEvidenciaDeCaidaOracle(
            String escenario,
            RuntimeException excepcion
    ) throws Exception {

        assertNotNull(escenario);

        simularErrorDeServicio(excepcion);

        comprobarError(
                postValido(),
                500,
                "ERROR_INTERNO",
                "Ocurrió un error interno al procesar la solicitud."
        );
    }

    // ======================================================
    // 10. ERROR INESPERADO Y TRACE ID
    // ======================================================

    @Test
    void debeResponder500NeutralAnteFalloInesperado()
            throws Exception {

        simularErrorDeServicio(
                new IllegalStateException(
                        "SECRETO_INTERNO ORA-00942"
                )
        );

        comprobarError(
                postValido(),
                500,
                "ERROR_INTERNO",
                "Ocurrió un error interno al procesar la solicitud."
        );
    }

    @Test
    void debeGenerarTraceIdsDiferentes()
            throws Exception {

        simularErrorDeServicio(
                new IllegalStateException("SECRETO_INTERNO")
        );

        String primero = comprobarError(
                postValido(),
                500,
                "ERROR_INTERNO",
                "Ocurrió un error interno al procesar la solicitud."
        );

        String segundo = comprobarError(
                postValido(),
                500,
                "ERROR_INTERNO",
                "Ocurrió un error interno al procesar la solicitud."
        );

        assertNotEquals(primero, segundo);
    }

    // ======================================================
    // 11. PROTECCION GET CON EL ADVICE REGISTRADO
    // ======================================================

    private static DetalleConciliacionLectura detalle() {
        return new DetalleConciliacionLectura(
                41L,
                LocalDateTime.of(2026, 11, 8, 15, 42, 7),
                "archivo_a.csv",
                "archivo_b.csv",
                "a".repeat(64),
                "b".repeat(64),
                5,
                5,
                VERSION,
                6L,
                conteos()
        );
    }

    @Test
    void debeConservarGetDetalle200ConAdvice()
            throws Exception {

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenReturn(detalle());

        mockMvc.perform(
                get(RUTA + "/41")
                        .accept(MediaType.APPLICATION_JSON)
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(41))
                .andExpect(jsonPath("$.versionReglas")
                        .value(VERSION));

        verify(servicioConsulta).obtenerConciliacion(41L);
        verifyNoInteractions(servicioConciliacion);
    }

    @Test
    void debeConservarGetDetalle400ConAdvice()
            throws Exception {

        mockMvc.perform(
                get(RUTA + "/0")
                        .accept(MediaType.APPLICATION_JSON)
        )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    @Test
    void debeConservarGetDetalle404ConAdvice()
            throws Exception {

        when(servicioConsulta.obtenerConciliacion(999L))
                .thenThrow(new NoSuchElementException(
                        "SECRETO_INTERNO"
                ));

        mockMvc.perform(
                get(RUTA + "/999")
                        .accept(MediaType.APPLICATION_JSON)
        )
                .andExpect(status().isNotFound())
                .andExpect(content().string(
                        org.hamcrest.Matchers.not(
                                org.hamcrest.Matchers.containsString(
                                        "\"codigo\":\"ERROR_INTERNO\""
                                )
                        )
                ));

        verify(servicioConsulta).obtenerConciliacion(999L);
        verifyNoInteractions(servicioConciliacion);
    }

    @Test
    void debeConservarGetResultados200ConAdvice()
            throws Exception {

        when(servicioConsulta.consultarResultados(
                41L, null, null, null
        )).thenReturn(
                new PaginaResultadosLectura(
                        List.of(),
                        0,
                        20,
                        0L,
                        0
                )
        );

        mockMvc.perform(
                get(RUTA + "/41/resultados")
                        .accept(MediaType.APPLICATION_JSON)
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanio").value(20));

        verify(servicioConsulta).consultarResultados(
                41L, null, null, null
        );

        verifyNoInteractions(servicioConciliacion);
    }

    @Test
    void debeConservarGetResultados400ConAdvice()
            throws Exception {

        mockMvc.perform(
                get(RUTA + "/41/resultados")
                        .param("tamanio", "0")
                        .accept(MediaType.APPLICATION_JSON)
        )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    @Test
    void debeConservarGetResultados404ConAdvice()
            throws Exception {

        when(servicioConsulta.consultarResultados(
                999L, null, null, null
        )).thenThrow(new NoSuchElementException(
                "SECRETO_INTERNO"
        ));

        mockMvc.perform(
                get(RUTA + "/999/resultados")
                        .accept(MediaType.APPLICATION_JSON)
        )
                .andExpect(status().isNotFound());

        verify(servicioConsulta).consultarResultados(
                999L, null, null, null
        );

        verifyNoInteractions(servicioConciliacion);
    }
}

// ==========================================================
// SEGUNDA CLASE DE NIVEL SUPERIOR (VISIBILIDAD DE PAQUETE)
// PRUEBAS HTTP REALES CON AISLAMIENTO DE ORACLE
// Solo se ejecuta con -Dconciliayc.http.real.enabled=true
// ==========================================================

@EnabledIfSystemProperty(
        named = "conciliayc.http.real.enabled",
        matches = "true"
)
@SpringBootTest(
        classes = ConciliacionCargaTransporteHttpTest.ConfiguracionTransporte.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.address=127.0.0.1",
                "server.port=0",
                "server.tomcat.max-swallow-size=5MB",
                "spring.main.web-application-type=servlet",
                "spring.data.jpa.repositories.enabled=false",
                "spring.data.jdbc.repositories.enabled=false",
                "spring.sql.init.mode=never"
        }
)
class ConciliacionCargaTransporteHttpTest {

    private static final String RUTA =
            "/api/v1/conciliaciones";

    private static final String VERSION =
            "C01-RN-1.0";

    private static final String BOUNDARY =
            "conciliayc-transporte-prueba";

    private static final int MAX_ARCHIVO =
            1_048_576;

    private static final int MAX_SOLICITUD =
            3_145_728;

    private final HttpClient cliente = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Autowired
    private ConfigurableApplicationContext contexto;

    @Autowired
    private Environment entorno;

    @Autowired
    private MultipartConfigElement multipartConfig;

    @Autowired
    private MultipartProperties multipartProperties;

    @MockitoBean
    private ServicioConciliacion servicioConciliacion;

    @MockitoBean
    private ServicioConsultaConciliacion servicioConsulta;

    // ======================================================
    // CONFIGURACION HTTP AISLADA
    // ======================================================

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration(
        exclude = {
            DataSourceAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class,
            DataSourceTransactionManagerAutoConfiguration.class
        }
    )
    @Import({
            ConciliacionCargaController.class,
            ConciliacionController.class,
            ConciliacionCargaExceptionHandler.class,
            ConciliacionResponseMapper.class
    })
    static class ConfiguracionTransporte {
    }

    // ======================================================
    // PROTECCION OBLIGATORIA ANTES DE CADA PRUEBA
    // ======================================================

    @BeforeEach
    void comprobarAislamientoAntesDeCadaPrueba() {
        verificarAislamiento();
    }

    private void verificarAislamiento() {

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        DataSource.class, false, false
                ).length,
                "PROHIBIDO: existe un DataSource"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        EntityManagerFactory.class, false, false
                ).length,
                "PROHIBIDO: existe EntityManagerFactory"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        JpaRepository.class, false, false
                ).length,
                "PROHIBIDO: existen repositorios JPA"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        JdbcTemplate.class, false, false
                ).length,
                "PROHIBIDO: existe JdbcTemplate"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        PlatformTransactionManager.class, false, false
                ).length,
                "PROHIBIDO: existe TransactionManager"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        com.conciliayc.ConciliaYcApplication.class,
                        false,
                        false
                ).length,
                "PROHIBIDO: se registro la aplicacion principal"
        );

        assertTrue(
                mockingDetails(servicioConciliacion).isMock(),
                "ServicioConciliacion debe ser un mock"
        );

        assertTrue(
                mockingDetails(servicioConsulta).isMock(),
                "ServicioConsultaConciliacion debe ser un mock"
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionCargaController.class
                ).length
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionController.class
                ).length
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionCargaExceptionHandler.class
                ).length
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionResponseMapper.class
                ).length
        );

        assertEquals(
                "127.0.0.1",
                entorno.getRequiredProperty("server.address")
        );

        assertEquals(
                "1MB",
                entorno.getRequiredProperty(
                        "spring.servlet.multipart.max-file-size"
                )
        );

        assertEquals(
                "3MB",
                entorno.getRequiredProperty(
                        "spring.servlet.multipart.max-request-size"
                )
        );

        assertEquals(
                MAX_ARCHIVO,
                multipartProperties.getMaxFileSize().toBytes()
        );

        assertEquals(
                MAX_SOLICITUD,
                multipartProperties.getMaxRequestSize().toBytes()
        );

        assertEquals(
                MAX_ARCHIVO,
                multipartConfig.getMaxFileSize()
        );

        assertEquals(
                MAX_SOLICITUD,
                multipartConfig.getMaxRequestSize()
        );

        int puerto = puerto();

        assertTrue(
                puerto > 0 && puerto <= 65535,
                "Puerto local invalido"
        );
    }

    private int puerto() {
        return entorno.getRequiredProperty(
                "local.server.port",
                Integer.class
        );
    }

    // ======================================================
    // DATOS SINTETICOS
    // ======================================================

    private static byte[] bytes(int longitud) {
        byte[] contenido = new byte[longitud];
        Arrays.fill(contenido, (byte) 'A');
        return contenido;
    }

    private static EnumMap<TipoResultado, Long> conteos() {
        EnumMap<TipoResultado, Long> resultado =
                new EnumMap<>(TipoResultado.class);

        for (TipoResultado tipo : TipoResultado.values()) {
            resultado.put(tipo, 0L);
        }

        resultado.put(TipoResultado.COINCIDENTE, 1L);

        return resultado;
    }

    private static ResumenConciliacionPersistida resumen() {
        return new ResumenConciliacionPersistida(
                41L,
                1,
                1,
                conteos()
        );
    }

    private void prepararRespuestaExitosa() {
        when(servicioConciliacion.ejecutar(
                anyString(),
                any(byte[].class),
                anyString(),
                any(byte[].class)
        )).thenReturn(resumen());

        when(servicioConciliacion.versionReglas())
                .thenReturn(VERSION);
    }

    private record Parte(
            String nombre,
            String nombreArchivo,
            String tipoContenido,
            byte[] contenido
    ) {
    }

    private static Parte archivoA(byte[] contenido) {
        return new Parte(
                "archivoA",
                "a.csv",
                "text/csv",
                contenido
        );
    }

    private static Parte archivoB(byte[] contenido) {
        return new Parte(
                "archivoB",
                "b.csv",
                "text/csv",
                contenido
        );
    }

    private static Parte campo(
            String nombre,
            byte[] contenido
    ) {
        return new Parte(
                nombre,
                null,
                "text/plain",
                contenido
        );
    }

    // ======================================================
    // SERIALIZACION MULTIPART REAL
    // ======================================================

    private static void escribirAscii(
            ByteArrayOutputStream salida,
            String valor
    ) {
        salida.writeBytes(
                valor.getBytes(StandardCharsets.US_ASCII)
        );
    }

    private static byte[] construirMultipart(
            Parte... partes
    ) {
        ByteArrayOutputStream salida =
                new ByteArrayOutputStream();

        for (Parte parte : partes) {

            escribirAscii(
                    salida,
                    "--" + BOUNDARY + "\r\n"
            );

            String disposicion =
                    "Content-Disposition: form-data; name=\""
                    + parte.nombre() + "\"";

            if (parte.nombreArchivo() != null) {
                disposicion +=
                        "; filename=\""
                        + parte.nombreArchivo()
                        + "\"";
            }

            escribirAscii(
                    salida,
                    disposicion + "\r\n"
            );

            if (parte.tipoContenido() != null) {
                escribirAscii(
                        salida,
                        "Content-Type: "
                        + parte.tipoContenido()
                        + "\r\n"
                );
            }

            escribirAscii(salida, "\r\n");

            salida.writeBytes(parte.contenido());

            escribirAscii(salida, "\r\n");
        }

        escribirAscii(
                salida,
                "--" + BOUNDARY + "--\r\n"
        );

        return salida.toByteArray();
    }

    // ======================================================
    // CLIENTE HTTP REAL
    // ======================================================

    private HttpResponse<String> enviar(
            String metodo,
            String ruta,
            String contentType,
            byte[] cuerpo
    ) throws Exception {

        // Se repite antes de CADA solicitud.
        verificarAislamiento();

        URI destino = URI.create(
                "http://127.0.0.1:"
                + puerto()
                + ruta
        );

        HttpRequest.Builder solicitud =
                HttpRequest.newBuilder(destino)
                        .timeout(Duration.ofSeconds(20))
                        .header(
                                "Accept",
                                "application/json"
                        );

        if (contentType != null) {
            solicitud.header(
                    "Content-Type",
                    contentType
            );
        }

        if ("GET".equals(metodo)) {
            solicitud.GET();
        } else if ("POST".equals(metodo)) {
            solicitud.POST(
                    HttpRequest.BodyPublishers
                            .ofByteArray(cuerpo)
            );
        } else {
            throw new IllegalArgumentException(
                    "Metodo HTTP no previsto"
            );
        }

        HttpResponse<String> respuesta =
                cliente.send(
                        solicitud.build(),
                        HttpResponse.BodyHandlers.ofString(
                                StandardCharsets.UTF_8
                        )
                );

        registrarResultado(
                metodo,
                ruta,
                cuerpo == null ? 0 : cuerpo.length,
                respuesta
        );

        return respuesta;
    }

    private HttpResponse<String> postMultipart(
            byte[] cuerpo
    ) throws Exception {
        return enviar(
                "POST",
                RUTA,
                "multipart/form-data; boundary=" + BOUNDARY,
                cuerpo
        );
    }

    private HttpResponse<String> get(
            String ruta
    ) throws Exception {
        return enviar(
                "GET",
                ruta,
                null,
                null
        );
    }

    private static void registrarResultado(
            String metodo,
            String ruta,
            int longitudCuerpo,
            HttpResponse<String> respuesta
    ) {
        String contenido = respuesta.body();

        String vistaPrevia = contenido.substring(
                0,
                Math.min(contenido.length(), 300)
        );

        System.out.printf(
                "TRANSPORTE %s %s | requestBytes=%d | "
                + "HTTP=%d | Content-Type=%s | body=%s%n",
                metodo,
                ruta,
                longitudCuerpo,
                respuesta.statusCode(),
                respuesta.headers()
                        .firstValue("Content-Type")
                        .orElse("(ausente)"),
                vistaPrevia
        );
    }

    private static String evidencia(
            HttpResponse<String> respuesta
    ) {
        return "HTTP=" + respuesta.statusCode()
                + "; body=" + respuesta.body();
    }

    // ======================================================
    // ASERCIONES DEL CONTRATO HTTP
    // ======================================================

    private void comprobarCreacion(
            HttpResponse<String> respuesta,
            byte[] contenidoA,
            byte[] contenidoB
    ) {

        assertEquals(
                201,
                respuesta.statusCode(),
                () -> evidencia(respuesta)
        );

        assertEquals(
                "/api/v1/conciliaciones/41",
                respuesta.headers()
                        .firstValue("Location")
                        .orElse(null)
        );

        assertEquals(
                41,
                ((Number) JsonPath.read(
                        respuesta.body(),
                        "$.id"
                )).intValue()
        );

        assertEquals(
                VERSION,
                (String) JsonPath.read(
                        respuesta.body(),
                        "$.versionReglas"
                )
        );

        verify(
                servicioConciliacion,
                times(1)
        ).ejecutar(
                eq("a.csv"),
                aryEq(contenidoA),
                eq("b.csv"),
                aryEq(contenidoB)
        );

        verify(
                servicioConciliacion,
                times(1)
        ).versionReglas();

        verifyNoMoreInteractions(servicioConciliacion);
        verifyNoInteractions(servicioConsulta);
    }

    private static void comprobarError(
            HttpResponse<String> respuesta,
            int estado,
            String codigo
    ) {

        assertEquals(
                estado,
                respuesta.statusCode(),
                () -> evidencia(respuesta)
        );

        assertTrue(
                respuesta.headers()
                        .firstValue("Content-Type")
                        .orElse("")
                        .startsWith("application/json"),
                () -> evidencia(respuesta)
        );

        Map<?, ?> json = JsonPath.read(
                respuesta.body(),
                "$"
        );

        assertEquals(
                Set.of(
                        "codigo",
                        "mensaje",
                        "fecha",
                        "traceId",
                        "detalles"
                ),
                json.keySet()
        );

        assertEquals(
                codigo,
                json.get("codigo")
        );

        assertTrue(json.get("mensaje") instanceof String);

        assertDoesNotThrow(
                () -> Instant.parse(
                        (String) json.get("fecha")
                )
        );

        assertDoesNotThrow(
                () -> UUID.fromString(
                        (String) json.get("traceId")
                )
        );

        assertTrue(json.get("detalles") instanceof List);

        assertTrue(
                ((List<?>) json.get("detalles")).isEmpty()
        );

        assertFalse(
                respuesta.body().contains("ORA-")
        );
    }

    // ======================================================
    // HTTP-00: CONTEXTO AISLADO
    // ======================================================

    @Test
    void debeMantenerAislamientoYLimitesEfectivos() {
        verificarAislamiento();
    }

    // ======================================================
    // HTTP-01: DOS ARCHIVOS PEQUENOS
    // ======================================================

    @Test
    void debeAceptarDosArchivosPequenos()
            throws Exception {

        byte[] a = bytes(128);
        byte[] b = bytes(64);

        prepararRespuestaExitosa();

        byte[] cuerpo = construirMultipart(
                archivoA(a),
                archivoB(b)
        );

        assertTrue(cuerpo.length < MAX_SOLICITUD);

        comprobarCreacion(
                postMultipart(cuerpo),
                a,
                b
        );
    }

    // ======================================================
    // HTTP-02: ARCHIVO DE EXACTAMENTE 1 MIB
    // ======================================================

    @Test
    void debeAceptarArchivoDeExactamenteUnMiB()
            throws Exception {

        byte[] a = bytes(MAX_ARCHIVO);
        byte[] b = bytes(64);

        assertEquals(MAX_ARCHIVO, a.length);

        prepararRespuestaExitosa();

        byte[] cuerpo = construirMultipart(
                archivoA(a),
                archivoB(b)
        );

        assertTrue(cuerpo.length < MAX_SOLICITUD);

        comprobarCreacion(
                postMultipart(cuerpo),
                a,
                b
        );
    }

    // ======================================================
    // HTTP-03: 1 MIB + 1 BYTE
    // ======================================================

    @Test
    void debeRechazarArchivoDeUnMiBMasUnByte()
            throws Exception {

        byte[] a = bytes(MAX_ARCHIVO + 1);
        byte[] b = bytes(64);

        assertEquals(
                1_048_577,
                a.length
        );

        byte[] cuerpo = construirMultipart(
                archivoA(a),
                archivoB(b)
        );

        HttpResponse<String> respuesta =
                postMultipart(cuerpo);

        comprobarError(
                respuesta,
                413,
                "HTTP_CARGA_EXCESIVA"
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // HTTP-04: DOS ARCHIVOS CERCANOS AL MAXIMO
    // ======================================================

    @Test
    void debeAceptarDosArchivosCercanosAUnMiB()
            throws Exception {

        byte[] a = bytes(MAX_ARCHIVO - 64);
        byte[] b = bytes(MAX_ARCHIVO - 64);

        prepararRespuestaExitosa();

        byte[] cuerpo = construirMultipart(
                archivoA(a),
                archivoB(b)
        );

        assertTrue(a.length <= MAX_ARCHIVO);
        assertTrue(b.length <= MAX_ARCHIVO);
        assertTrue(cuerpo.length < MAX_SOLICITUD);

        comprobarCreacion(
                postMultipart(cuerpo),
                a,
                b
        );
    }

    // ======================================================
    // HTTP-05: SOLICITUD TOTAL SUPERIOR A 3 MIB
    // ======================================================

    @Test
    void debeRechazarSolicitudMultipartMayorDeTresMiB()
            throws Exception {

        byte[] a = bytes(MAX_ARCHIVO);
        byte[] b = bytes(MAX_ARCHIVO);

        byte[] relleno1 = bytes(600 * 1024);
        byte[] relleno2 = bytes(600 * 1024);

        byte[] cuerpo = construirMultipart(
                archivoA(a),
                archivoB(b),
                campo("rellenoPrueba1", relleno1),
                campo("rellenoPrueba2", relleno2)
        );

        assertEquals(MAX_ARCHIVO, a.length);
        assertEquals(MAX_ARCHIVO, b.length);

        assertTrue(
                cuerpo.length > MAX_SOLICITUD,
                "No se supero el limite total de 3 MiB"
        );

        System.out.println(
                "CUERPO MULTIPART EXACTO: "
                + cuerpo.length + " bytes"
        );

        HttpResponse<String> respuesta =
                postMultipart(cuerpo);

        comprobarError(
                respuesta,
                413,
                "HTTP_CARGA_EXCESIVA"
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // HTTP-06 Y HTTP-07: PARTES OBLIGATORIAS
    // ======================================================

    @Test
    void debeRechazarArchivoAAusente()
            throws Exception {

        byte[] cuerpo = construirMultipart(
                archivoB(bytes(64))
        );

        comprobarError(
                postMultipart(cuerpo),
                400,
                "HTTP_ARCHIVO_A_FALTANTE"
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    @Test
    void debeRechazarArchivoBAusente()
            throws Exception {

        byte[] cuerpo = construirMultipart(
                archivoA(bytes(64))
        );

        comprobarError(
                postMultipart(cuerpo),
                400,
                "HTTP_ARCHIVO_B_FALTANTE"
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // HTTP-08: CONTENT-TYPE INCOMPATIBLE
    // ======================================================

    @Test
    void debeRechazarContentTypeIncompatible()
            throws Exception {

        HttpResponse<String> respuesta = enviar(
                "POST",
                RUTA,
                "application/json",
                "{}".getBytes(StandardCharsets.UTF_8)
        );

        comprobarError(
                respuesta,
                415,
                "HTTP_TIPO_NO_ADMITIDO"
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // HTTP-09: MULTIPART MAL FORMADO
    // ======================================================

    @Test
    void debeRegistrarRechazoMultipartMalFormado()
            throws Exception {

        String cuerpoIncompleto =
                "--" + BOUNDARY + "\r\n"
                + "Content-Disposition: form-data; "
                + "name=\"archivoA\"; filename=\"a.csv\"\r\n"
                + "Content-Type: text/csv\r\n"
                + "\r\n"
                + "contenido-incompleto";

        HttpResponse<String> respuesta = enviar(
                "POST",
                RUTA,
                "multipart/form-data; boundary=" + BOUNDARY,
                cuerpoIncompleto.getBytes(
                        StandardCharsets.US_ASCII
                )
        );

        assertEquals(
                400,
                respuesta.statusCode(),
                () -> evidencia(respuesta)
        );

        String codigo = JsonPath.read(
                respuesta.body(),
                "$.codigo"
        );

        assertTrue(
                Set.of(
                        "HTTP_MULTIPART_INVALIDO",
                        "HTTP_ARCHIVO_A_FALTANTE",
                        "HTTP_ARCHIVO_B_FALTANTE"
                ).contains(codigo),
                () -> evidencia(respuesta)
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // HTTP-10: GET API-02 CON ADVICE REAL
    // ======================================================

    private static DetalleConciliacionLectura detalle() {
        return new DetalleConciliacionLectura(
                41L,
                LocalDateTime.of(2026, 11, 8, 15, 42, 7),
                "a.csv",
                "b.csv",
                "a".repeat(64),
                "b".repeat(64),
                1,
                1,
                VERSION,
                1L,
                conteos()
        );
    }

    @Test
    void debeConservarGetDetalle200()
            throws Exception {

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenReturn(detalle());

        HttpResponse<String> respuesta =
                get(RUTA + "/41");

        assertEquals(
                200,
                respuesta.statusCode(),
                () -> evidencia(respuesta)
        );

        assertEquals(
                41,
                ((Number) JsonPath.read(
                        respuesta.body(),
                        "$.id"
                )).intValue()
        );

        verifyNoInteractions(servicioConciliacion);
    }

    @Test
    void debeConservarGetDetalle400()
            throws Exception {

        HttpResponse<String> respuesta =
                get(RUTA + "/0");

        assertEquals(
                400,
                respuesta.statusCode(),
                () -> evidencia(respuesta)
        );

        assertFalse(
                respuesta.body().contains(
                        "\"codigo\":\"ERROR_INTERNO\""
                )
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    @Test
    void debeConservarGetDetalle404()
            throws Exception {

        when(servicioConsulta.obtenerConciliacion(999L))
                .thenThrow(
                        new NoSuchElementException(
                                "No encontrado"
                        )
                );

        HttpResponse<String> respuesta =
                get(RUTA + "/999");

        assertEquals(
                404,
                respuesta.statusCode(),
                () -> evidencia(respuesta)
        );

        assertFalse(
                respuesta.body().contains(
                        "\"codigo\":\"ERROR_INTERNO\""
                )
        );

        verifyNoInteractions(servicioConciliacion);
    }

    // ======================================================
    // HTTP-11: GET API-03 CON ADVICE REAL
    // ======================================================

    @Test
    void debeConservarGetResultados200()
            throws Exception {

        when(servicioConsulta.consultarResultados(
                41L, null, null, null
        )).thenReturn(
                new PaginaResultadosLectura(
                        List.of(),
                        0,
                        20,
                        0L,
                        0
                )
        );

        HttpResponse<String> respuesta =
                get(RUTA + "/41/resultados");

        assertEquals(
                200,
                respuesta.statusCode(),
                () -> evidencia(respuesta)
        );

        assertEquals(
                0,
                ((Number) JsonPath.read(
                        respuesta.body(),
                        "$.pagina"
                )).intValue()
        );

        verifyNoInteractions(servicioConciliacion);
    }

    @Test
    void debeConservarGetResultados400()
            throws Exception {

        HttpResponse<String> respuesta =
                get(RUTA + "/41/resultados?tamanio=0");

        assertEquals(
                400,
                respuesta.statusCode(),
                () -> evidencia(respuesta)
        );

        assertFalse(
                respuesta.body().contains(
                        "\"codigo\":\"ERROR_INTERNO\""
                )
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    @Test
    void debeConservarGetResultados404()
            throws Exception {

        when(servicioConsulta.consultarResultados(
                999L, null, null, null
        )).thenThrow(
                new NoSuchElementException(
                        "No encontrado"
                )
        );

        HttpResponse<String> respuesta =
                get(RUTA + "/999/resultados");

        assertEquals(
                404,
                respuesta.statusCode(),
                () -> evidencia(respuesta)
        );

        assertFalse(
                respuesta.body().contains(
                        "\"codigo\":\"ERROR_INTERNO\""
                )
        );

        verifyNoInteractions(servicioConciliacion);
    }
}

// ==========================================================
// TERCERA CLASE DE NIVEL SUPERIOR (VISIBILIDAD DE PAQUETE)
// E07.4.2 — VERIFICACION DE ESCUCHA LOCAL
//
// Solo se ejecuta con:
// -Dconciliayc.http.bind.enabled=true
//
// NO utiliza ConciliaYcApplication.
// NO sobrescribe server.address.
// NO realiza solicitudes HTTP ni operaciones Oracle.
// ==========================================================

@EnabledIfSystemProperty(
        named = "conciliayc.http.bind.enabled",
        matches = "true"
)
@SpringBootTest(
        classes =
                ConciliacionCargaTransporteHttpTest
                        .ConfiguracionTransporte.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.port=0",
                "spring.main.web-application-type=servlet",
                "spring.data.jpa.repositories.enabled=false",
                "spring.data.jdbc.repositories.enabled=false",
                "spring.sql.init.mode=never"
        }
)
class ConciliacionEscuchaLocalTest {

    private static final String DIRECCION_ESPERADA =
            "127.0.0.1";

    private static final long MAX_ARCHIVO =
            1_048_576L;

    private static final long MAX_SOLICITUD =
            3_145_728L;

    // ======================================================
    // CONTEXTO Y CONFIGURACION EFECTIVA
    // ======================================================

    @Autowired
    private ServletWebServerApplicationContext contexto;

    @Autowired
    private ConfigurableEnvironment entorno;

    @Autowired
    private ServerProperties serverProperties;

    @Autowired
    private MultipartProperties multipartProperties;

    @Autowired
    private MultipartConfigElement multipartConfig;

    // ======================================================
    // SERVICIOS SIMULADOS
    // ======================================================

    @MockitoBean
    private ServicioConciliacion servicioConciliacion;

    @MockitoBean
    private ServicioConsultaConciliacion servicioConsulta;

    // ======================================================
    // PROTECCION DE ORACLE ANTES DE CADA PRUEBA
    // ======================================================

    @BeforeEach
    void verificarAislamientoAntesDeCadaPrueba() {

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        DataSource.class,
                        false,
                        false
                ).length,
                "PROHIBIDO: existe DataSource"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        EntityManagerFactory.class,
                        false,
                        false
                ).length,
                "PROHIBIDO: existe EntityManagerFactory"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        JpaRepository.class,
                        false,
                        false
                ).length,
                "PROHIBIDO: existen repositorios JPA"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        JdbcTemplate.class,
                        false,
                        false
                ).length,
                "PROHIBIDO: existe JdbcTemplate"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        PlatformTransactionManager.class,
                        false,
                        false
                ).length,
                "PROHIBIDO: existe TransactionManager"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        com.conciliayc.ConciliaYcApplication.class,
                        false,
                        false
                ).length,
                "PROHIBIDO: se registro la aplicacion principal"
        );

        assertTrue(
                mockingDetails(servicioConciliacion).isMock(),
                "ServicioConciliacion debe ser Mockito"
        );

        assertTrue(
                mockingDetails(servicioConsulta).isMock(),
                "ServicioConsultaConciliacion debe ser Mockito"
        );

        assertSame(
                servicioConciliacion,
                contexto.getBean(ServicioConciliacion.class)
        );

        assertSame(
                servicioConsulta,
                contexto.getBean(ServicioConsultaConciliacion.class)
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionCargaController.class
                ).length
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionController.class
                ).length
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionCargaExceptionHandler.class
                ).length
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionResponseMapper.class
                ).length
        );
    }

    // ======================================================
    // PRUEBA UNICA DE E07.4.2
    // ======================================================

    @Test
    void debeCargarDireccionHabitualYVincularTomcatALoopback()
            throws Exception {

        // Primero verificar el aislamiento de persistencia.
        verificarAislamientoAntesDeCadaPrueba();

        // --------------------------------------------------
        // 1. VALOR EFECTIVO DE SPRING
        // --------------------------------------------------

        assertEquals(
                DIRECCION_ESPERADA,
                entorno.getRequiredProperty("server.address"),
                "server.address tiene un valor inesperado"
        );

        // --------------------------------------------------
        // 2. IDENTIFICAR LA FUENTE EFECTIVA
        //
        // Se omite el adaptador sintetico
        // configurationProperties, pero se revisan las
        // fuentes reales en su orden de precedencia.
        // --------------------------------------------------

        PropertySource<?> fuenteEfectiva = null;

        for (PropertySource<?> fuente
                : entorno.getPropertySources()) {

            if ("configurationProperties".equals(
                    fuente.getName()
            )) {
                continue;
            }

            if (fuente.getProperty("server.address") != null) {
                fuenteEfectiva = fuente;
                break;
            }
        }

        assertNotNull(
                fuenteEfectiva,
                "No se localizo el origen de server.address"
        );

        // --------------------------------------------------
        // 3. EXIGIR ORIGEN RASTREABLE DE ARCHIVO
        // --------------------------------------------------

        Origin origen = OriginLookup.getOrigin(
                fuenteEfectiva,
                "server.address"
        );

        TextResourceOrigin origenArchivo = assertInstanceOf(
                TextResourceOrigin.class,
                origen,
                "La propiedad no procede de un recurso "
                        + "de texto rastreable"
        );

        Resource recursoOrigen = origenArchivo.getResource();

        assertNotNull(
                recursoOrigen,
                "No se identifico el recurso de origen"
        );

        // --------------------------------------------------
        // 4. EXIGIR EL APPLICATION.PROPERTIES HABITUAL
        //
        // El URL debe ser exactamente el mismo que el
        // application.properties del classpath principal.
        // --------------------------------------------------

        ClassPathResource recursoHabitual =
                new ClassPathResource("application.properties");

        assertTrue(
                recursoHabitual.exists(),
                "No existe application.properties en el classpath"
        );

        assertEquals(
                recursoHabitual.getURL().toExternalForm(),
                recursoOrigen.getURL().toExternalForm(),
                "server.address fue sobrescrita por un "
                        + "recurso distinto del habitual"
        );

        // --------------------------------------------------
        // 5. SERVERPROPERTIES: DIRECCION VINCULADA
        // --------------------------------------------------

        InetAddress direccionSpring =
                serverProperties.getAddress();

        assertNotNull(
                direccionSpring,
                "ServerProperties no recibio server.address"
        );

        assertInstanceOf(
                Inet4Address.class,
                direccionSpring,
                "ServerProperties no utiliza IPv4"
        );

        assertTrue(
                direccionSpring.isLoopbackAddress(),
                "ServerProperties no utiliza loopback"
        );

        assertEquals(
                DIRECCION_ESPERADA,
                direccionSpring.getHostAddress()
        );

        // --------------------------------------------------
        // 6. SERVIDOR TOMCAT REAL
        // --------------------------------------------------

        TomcatWebServer servidor = assertInstanceOf(
                TomcatWebServer.class,
                contexto.getWebServer(),
                "El servidor embebido no es Tomcat"
        );

        int puerto = servidor.getPort();

        assertTrue(
                puerto > 0 && puerto <= 65535,
                "Puerto real de Tomcat invalido"
        );

        assertEquals(
                puerto,
                entorno.getRequiredProperty(
                        "local.server.port",
                        Integer.class
                )
        );

        // --------------------------------------------------
        // 7. INSPECCION DE TODOS LOS CONECTORES
        // --------------------------------------------------

        Connector[] conectores =
                servidor.getTomcat()
                        .getService()
                        .findConnectors();

        assertEquals(
                1,
                conectores.length,
                "Se esperaba un unico conector HTTP"
        );

        Connector conector = conectores[0];

        assertTrue(
                conector.getProtocolHandler()
                        instanceof AbstractProtocol<?>,
                "El conector no utiliza AbstractProtocol"
        );

        AbstractProtocol<?> protocolo =
                (AbstractProtocol<?>)
                        conector.getProtocolHandler();

        InetAddress direccionTomcat =
                protocolo.getAddress();

        assertNotNull(
                direccionTomcat,
                "Tomcat no tiene una direccion explicita"
        );

        assertInstanceOf(
                Inet4Address.class,
                direccionTomcat,
                "Tomcat no utiliza IPv4"
        );

        assertTrue(
                direccionTomcat.isLoopbackAddress(),
                "Tomcat no escucha exclusivamente en loopback"
        );

        assertEquals(
                DIRECCION_ESPERADA,
                direccionTomcat.getHostAddress(),
                "Tomcat no utiliza 127.0.0.1"
        );

        assertEquals(
                direccionSpring,
                direccionTomcat,
                "Spring y Tomcat tienen direcciones diferentes"
        );

        assertEquals(
                puerto,
                conector.getLocalPort(),
                "El conector no esta vinculado al puerto real"
        );

        // --------------------------------------------------
        // 8. LIMITES MULTIPART EFECTIVOS
        // --------------------------------------------------

        assertEquals(
                "1MB",
                entorno.getRequiredProperty(
                        "spring.servlet.multipart.max-file-size"
                )
        );

        assertEquals(
                "3MB",
                entorno.getRequiredProperty(
                        "spring.servlet.multipart.max-request-size"
                )
        );

        assertEquals(
                MAX_ARCHIVO,
                multipartProperties
                        .getMaxFileSize()
                        .toBytes()
        );

        assertEquals(
                MAX_SOLICITUD,
                multipartProperties
                        .getMaxRequestSize()
                        .toBytes()
        );

        assertEquals(
                MAX_ARCHIVO,
                multipartConfig.getMaxFileSize()
        );

        assertEquals(
                MAX_SOLICITUD,
                multipartConfig.getMaxRequestSize()
        );

        // --------------------------------------------------
        // 9. NINGUNA INVOCACION DE SERVICIOS
        // --------------------------------------------------

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );

        // --------------------------------------------------
        // 10. EVIDENCIA FINAL
        // --------------------------------------------------

        System.out.println(
                "E07.4.2: ORIGEN="
                        + recursoOrigen.getDescription()
        );

        System.out.println(
                "E07.4.2: SERVER_ADDRESS="
                        + direccionSpring.getHostAddress()
        );

        System.out.println(
                "E07.4.2: TOMCAT_ADDRESS="
                        + direccionTomcat.getHostAddress()
        );

        System.out.println(
                "E07.4.2: TOMCAT_PORT="
                        + conector.getLocalPort()
        );

        System.out.println(
                "E07.4.2: ORACLE_JPA=EXCLUIDOS"
        );

        System.out.println(
                "E07.4.2: SERVICIOS=MOCKITO"
        );

        System.out.println(
                "E07.4.2: MULTIPART=1048576/3145728"
        );
    }
}
