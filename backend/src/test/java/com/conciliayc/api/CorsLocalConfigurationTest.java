package com.conciliayc.api;

import com.conciliayc.application.PaginaResultadosLectura;
import com.conciliayc.application.ResumenConciliacionPersistida;
import com.conciliayc.application.ServicioConciliacion;
import com.conciliayc.application.ServicioConsultaConciliacion;
import com.conciliayc.config.CorsLocalConfiguration;
import com.conciliayc.domain.model.TipoResultado;

import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManagerFactory;
import jakarta.servlet.MultipartConfigElement;

import javax.sql.DataSource;

import org.apache.catalina.connector.Connector;
import org.apache.coyote.AbstractProtocol;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.servlet.autoconfigure.MultipartProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.tomcat.TomcatWebServer;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// ==========================================================
// E07.4.3 — CORS-01 A CORS-10
// SOLO CON HABILITACION EXPLICITA
// ==========================================================

@EnabledIfSystemProperty(
        named = "conciliayc.cors.real.enabled",
        matches = "true"
)
@SpringBootTest(
        classes = {
                ConciliacionCargaTransporteHttpTest
                        .ConfiguracionTransporte.class,
                CorsLocalConfiguration.class
        },
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.address=127.0.0.1",
                "server.port=0",
                "spring.main.web-application-type=servlet",
                "spring.data.jpa.repositories.enabled=false",
                "spring.data.jdbc.repositories.enabled=false",
                "spring.sql.init.mode=never"
        }
)
class CorsLocalConfigurationTest {

    static final String ORIGEN =
            "http://localhost:4200";

    static final String EXTERNO =
            "http://127.0.0.1:4200";

    static final String NO_AUTORIZADO =
            "https://origen-no-autorizado.example";

    static final String RUTA =
            "/api/v1/conciliaciones";

    private static final String BOUNDARY =
            "conciliayc-cors-prueba";

    private static final HttpClient CLIENTE =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .build();

    @Autowired
    private ServletWebServerApplicationContext contexto;

    @Autowired
    private Environment entorno;

    @MockitoBean
    private ServicioConciliacion servicioConciliacion;

    @MockitoBean
    private ServicioConsultaConciliacion servicioConsulta;

    // ======================================================
    // AISLAMIENTO COMPARTIDO CON CORS-11
    // ======================================================

    @BeforeEach
    void antesDeCadaPrueba() {
        verificarAislamiento(
                contexto,
                entorno,
                servicioConciliacion,
                servicioConsulta
        );
    }

    static void verificarAislamiento(
            ServletWebServerApplicationContext contexto,
            Environment entorno,
            ServicioConciliacion servicioConciliacion,
            ServicioConsultaConciliacion servicioConsulta
    ) {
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

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        com.conciliayc.ConciliaYcApplication.class,
                        false,
                        false
                ).length
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        CorsLocalConfiguration.class
                ).length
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

        assertTrue(
                mockingDetails(servicioConciliacion).isMock()
        );

        assertTrue(
                mockingDetails(servicioConsulta).isMock()
        );

        assertSame(
                servicioConciliacion,
                contexto.getBean(ServicioConciliacion.class)
        );

        assertSame(
                servicioConsulta,
                contexto.getBean(
                        ServicioConsultaConciliacion.class
                )
        );

        assertEquals(
                "127.0.0.1",
                entorno.getRequiredProperty("server.address")
        );

        TomcatWebServer servidor = assertInstanceOf(
                TomcatWebServer.class,
                contexto.getWebServer()
        );

        int puerto = servidor.getPort();

        assertTrue(puerto > 0 && puerto <= 65535);

        assertEquals(
                puerto,
                entorno.getRequiredProperty(
                        "local.server.port",
                        Integer.class
                )
        );

        Connector[] conectores = servidor.getTomcat()
                .getService()
                .findConnectors();

        assertEquals(1, conectores.length);

        assertTrue(
                conectores[0].getProtocolHandler()
                        instanceof AbstractProtocol<?>
        );

        AbstractProtocol<?> protocolo =
                (AbstractProtocol<?>)
                        conectores[0].getProtocolHandler();

        assertNotNull(protocolo.getAddress());

        assertEquals(
                "127.0.0.1",
                protocolo.getAddress().getHostAddress()
        );

        MultipartProperties multipart =
                contexto.getBean(MultipartProperties.class);

        MultipartConfigElement servletMultipart =
                contexto.getBean(MultipartConfigElement.class);

        assertEquals(
                1_048_576L,
                multipart.getMaxFileSize().toBytes()
        );

        assertEquals(
                3_145_728L,
                multipart.getMaxRequestSize().toBytes()
        );

        assertEquals(
                1_048_576L,
                servletMultipart.getMaxFileSize()
        );

        assertEquals(
                3_145_728L,
                servletMultipart.getMaxRequestSize()
        );
    }

    private int puerto() {
        return entorno.getRequiredProperty(
                "local.server.port",
                Integer.class
        );
    }

    // ======================================================
    // CLIENTE HTTP REAL COMPARTIDO
    // ======================================================

    private static URI destino(int puerto, String ruta) {
        return URI.create(
                "http://127.0.0.1:" + puerto + ruta
        );
    }

    static HttpResponse<String> preflight(
            int puerto,
            String ruta,
            String origen,
            String metodoSolicitado,
            String encabezadosSolicitados
    ) throws Exception {

        HttpRequest.Builder builder =
                HttpRequest.newBuilder(
                        destino(puerto, ruta)
                )
                .timeout(Duration.ofSeconds(15))
                .header("Origin", origen)
                .header(
                        "Access-Control-Request-Method",
                        metodoSolicitado
                );

        if (encabezadosSolicitados != null
                && !encabezadosSolicitados.isBlank()) {
            builder.header(
                    "Access-Control-Request-Headers",
                    encabezadosSolicitados
            );
        }

        HttpRequest solicitud = builder.method(
                "OPTIONS",
                HttpRequest.BodyPublishers.noBody()
        ).build();

        return enviar(solicitud);
    }

    static HttpResponse<String> obtener(
            int puerto,
            String ruta,
            String origen
    ) throws Exception {

        HttpRequest.Builder builder =
                HttpRequest.newBuilder(
                        destino(puerto, ruta)
                )
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json")
                .GET();

        if (origen != null) {
            builder.header("Origin", origen);
        }

        return enviar(builder.build());
    }

    static HttpResponse<String> publicar(
            int puerto,
            String origen
    ) throws Exception {

        HttpRequest.Builder builder =
                HttpRequest.newBuilder(
                        destino(puerto, RUTA)
                )
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json")
                .header(
                        "Content-Type",
                        "multipart/form-data; boundary="
                                + BOUNDARY
                );

        if (origen != null) {
            builder.header("Origin", origen);
        }

        builder.POST(
                HttpRequest.BodyPublishers.ofByteArray(
                        cuerpoMultipart()
                )
        );

        return enviar(builder.build());
    }

    private static HttpResponse<String> enviar(
            HttpRequest solicitud
    ) throws Exception {

        return CLIENTE.send(
                solicitud,
                HttpResponse.BodyHandlers.ofString(
                        StandardCharsets.UTF_8
                )
        );
    }

    private static byte[] cuerpoMultipart() {
        String cuerpo =
                "--" + BOUNDARY + "\r\n"
                + "Content-Disposition: form-data; "
                + "name=\"archivoA\"; filename=\"a.csv\"\r\n"
                + "Content-Type: text/csv\r\n"
                + "\r\n"
                + "contenido-sintetico-a\r\n"
                + "--" + BOUNDARY + "\r\n"
                + "Content-Disposition: form-data; "
                + "name=\"archivoB\"; filename=\"b.csv\"\r\n"
                + "Content-Type: text/csv\r\n"
                + "\r\n"
                + "contenido-sintetico-b\r\n"
                + "--" + BOUNDARY + "--\r\n";

        return cuerpo.getBytes(StandardCharsets.US_ASCII);
    }

    // ======================================================
    // ASERCIONES CORS
    // ======================================================

    private static String cabecera(
            HttpResponse<String> respuesta,
            String nombre
    ) {
        return respuesta.headers()
                .firstValue(nombre)
                .orElse("");
    }

    private static Set<String> tokens(
            HttpResponse<String> respuesta,
            String nombre
    ) {
        return Arrays.stream(
                cabecera(respuesta, nombre).split(",")
        )
        .map(String::trim)
        .filter(valor -> !valor.isEmpty())
        .map(valor -> valor.toLowerCase(Locale.ROOT))
        .collect(Collectors.toSet());
    }

    static void comprobarCorsAutorizado(
            HttpResponse<String> respuesta,
            String origen
    ) {
        assertEquals(
                origen,
                cabecera(
                        respuesta,
                        "Access-Control-Allow-Origin"
                )
        );

        assertNotEquals(
                "*",
                cabecera(
                        respuesta,
                        "Access-Control-Allow-Origin"
                )
        );

        assertNotEquals(
                "true",
                cabecera(
                        respuesta,
                        "Access-Control-Allow-Credentials"
                ).toLowerCase(Locale.ROOT)
        );
    }

    static void comprobarPreflightAutorizado(
            HttpResponse<String> respuesta,
            String origen,
            String metodo,
            String... encabezados
    ) {
        assertEquals(
                200,
                respuesta.statusCode(),
                respuesta.body()
        );

        comprobarCorsAutorizado(respuesta, origen);

        Set<String> metodos = tokens(
                respuesta,
                "Access-Control-Allow-Methods"
        );

        assertTrue(
                metodos.contains(
                        metodo.toLowerCase(Locale.ROOT)
                )
        );

        assertFalse(metodos.contains("put"));
        assertFalse(metodos.contains("delete"));
        assertFalse(metodos.contains("*"));

        Set<String> permitidos = tokens(
                respuesta,
                "Access-Control-Allow-Headers"
        );

        for (String encabezado : encabezados) {
            assertTrue(
                    permitidos.contains(
                            encabezado.toLowerCase(Locale.ROOT)
                    ),
                    "Encabezado CORS ausente: " + encabezado
            );
        }

        assertFalse(permitidos.contains("*"));
    }

    static void comprobarCorsRechazado(
            HttpResponse<String> respuesta
    ) {
        assertTrue(
                respuesta.statusCode() == 403
                        || respuesta.statusCode() == 405,
                "Rechazo HTTP inesperado: "
                        + respuesta.statusCode()
        );

        assertEquals(
                "",
                cabecera(
                        respuesta,
                        "Access-Control-Allow-Origin"
                )
        );

        assertNotEquals(
                "true",
                cabecera(
                        respuesta,
                        "Access-Control-Allow-Credentials"
                ).toLowerCase(Locale.ROOT)
        );
    }

    private void prepararCreacion() {
        EnumMap<TipoResultado, Long> conteos =
                new EnumMap<>(TipoResultado.class);

        for (TipoResultado tipo : TipoResultado.values()) {
            conteos.put(tipo, 0L);
        }

        conteos.put(TipoResultado.COINCIDENTE, 1L);

        when(servicioConciliacion.ejecutar(
                eq("a.csv"),
                any(byte[].class),
                eq("b.csv"),
                any(byte[].class)
        )).thenReturn(
                new ResumenConciliacionPersistida(
                        41L,
                        1,
                        1,
                        conteos
                )
        );

        when(servicioConciliacion.versionReglas())
                .thenReturn("C01-RN-1.0");
    }

    // ======================================================
    // CORS-01 — PREFLIGHT POST AUTORIZADO
    // ======================================================

    @Test
    void debeAutorizarPreflightPostDesdeAngular()
            throws Exception {

        HttpResponse<String> respuesta = preflight(
                puerto(),
                RUTA,
                ORIGEN,
                "POST",
                "content-type,accept"
        );

        comprobarPreflightAutorizado(
                respuesta,
                ORIGEN,
                "POST",
                "Content-Type",
                "Accept"
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // CORS-02 — PREFLIGHT GET API-02
    // ======================================================

    @Test
    void debeAutorizarPreflightGetDetalle()
            throws Exception {

        HttpResponse<String> respuesta = preflight(
                puerto(),
                RUTA + "/41",
                ORIGEN,
                "GET",
                "accept"
        );

        comprobarPreflightAutorizado(
                respuesta,
                ORIGEN,
                "GET",
                "Accept"
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // CORS-03 — PREFLIGHT GET API-03
    // ======================================================

    @Test
    void debeAutorizarPreflightGetResultados()
            throws Exception {

        HttpResponse<String> respuesta = preflight(
                puerto(),
                RUTA + "/41/resultados",
                ORIGEN,
                "GET",
                "accept"
        );

        comprobarPreflightAutorizado(
                respuesta,
                ORIGEN,
                "GET",
                "Accept"
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // CORS-04 — POST REAL DESDE ANGULAR, HTTP 201
    // ======================================================

    @Test
    void debeConservarPost201ConOrigenAutorizado()
            throws Exception {

        prepararCreacion();

        HttpResponse<String> respuesta = publicar(
                puerto(),
                ORIGEN
        );

        assertEquals(
                201,
                respuesta.statusCode(),
                respuesta.body()
        );

        comprobarCorsAutorizado(respuesta, ORIGEN);

        assertEquals(
                "/api/v1/conciliaciones/41",
                cabecera(respuesta, "Location")
        );

        assertTrue(
                tokens(
                        respuesta,
                        "Access-Control-Expose-Headers"
                ).contains("location")
        );

        assertEquals(
                41,
                ((Number) JsonPath.read(
                        respuesta.body(),
                        "$.id"
                )).intValue()
        );

        assertEquals(
                "C01-RN-1.0",
                JsonPath.read(
                        respuesta.body(),
                        "$.versionReglas"
                )
        );

        verify(
                servicioConciliacion,
                times(1)
        ).ejecutar(
                eq("a.csv"),
                any(byte[].class),
                eq("b.csv"),
                any(byte[].class)
        );

        verify(
                servicioConciliacion,
                times(1)
        ).versionReglas();

        verifyNoMoreInteractions(servicioConciliacion);
        verifyNoInteractions(servicioConsulta);
    }

    // ======================================================
    // CORS-05 — GET REAL AUTORIZADO, HTTP 200
    // ======================================================

    @Test
    void debeConservarGet200ConOrigenAutorizado()
            throws Exception {

        when(servicioConsulta.consultarResultados(
                41L,
                null,
                null,
                null
        )).thenReturn(
                new PaginaResultadosLectura(
                        List.of(),
                        0,
                        20,
                        0L,
                        0
                )
        );

        HttpResponse<String> respuesta = obtener(
                puerto(),
                RUTA + "/41/resultados",
                ORIGEN
        );

        assertEquals(
                200,
                respuesta.statusCode(),
                respuesta.body()
        );

        comprobarCorsAutorizado(respuesta, ORIGEN);

        assertEquals(
                0,
                ((Number) JsonPath.read(
                        respuesta.body(),
                        "$.pagina"
                )).intValue()
        );

        verify(servicioConsulta).consultarResultados(
                41L,
                null,
                null,
                null
        );

        verifyNoInteractions(servicioConciliacion);
    }

    // ======================================================
    // CORS-06 — PREFLIGHT DE ORIGEN NO AUTORIZADO
    // ======================================================

    @Test
    void debeRechazarPreflightDeOrigenExterno()
            throws Exception {

        HttpResponse<String> respuesta = preflight(
                puerto(),
                RUTA,
                NO_AUTORIZADO,
                "POST",
                "content-type"
        );

        comprobarCorsRechazado(respuesta);

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // CORS-07 — SOLICITUD REAL DE ORIGEN NO AUTORIZADO
    // ======================================================

    @Test
    void debeRechazarGetRealDeOrigenExterno()
            throws Exception {

        HttpResponse<String> respuesta = obtener(
                puerto(),
                RUTA + "/41/resultados",
                NO_AUTORIZADO
        );

        comprobarCorsRechazado(respuesta);

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // CORS-08 — METODOS PUT Y DELETE NO AUTORIZADOS
    // ======================================================

    @Test
    void debeRechazarPreflightPutYDelete()
            throws Exception {

        for (String metodo : List.of("PUT", "DELETE")) {

            HttpResponse<String> respuesta = preflight(
                    puerto(),
                    RUTA,
                    ORIGEN,
                    metodo,
                    "content-type"
            );

            comprobarCorsRechazado(respuesta);
        }

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // CORS-09 — ENCABEZADO NO AUTORIZADO
    // ======================================================

    @Test
    void debeRechazarEncabezadoNoPermitido()
            throws Exception {

        // Caso 1: solicitud mixta.
        // Spring puede responder 200, pero no debe
        // autorizar el encabezado desconocido.

        HttpResponse<String> respuestaMixta = preflight(
                puerto(),
                RUTA,
                ORIGEN,
                "POST",
                "content-type,x-no-autorizado"
        );

        assertEquals(
                200,
                respuestaMixta.statusCode(),
                respuestaMixta.body()
        );

        comprobarCorsAutorizado(
                respuestaMixta,
                ORIGEN
        );

        Set<String> encabezadosPermitidos = tokens(
                respuestaMixta,
                "Access-Control-Allow-Headers"
        );

        assertTrue(
                encabezadosPermitidos.contains("content-type")
        );

        assertFalse(
                encabezadosPermitidos.contains("x-no-autorizado"),
                "CORS no debe autorizar encabezados desconocidos"
        );

        assertFalse(
                encabezadosPermitidos.contains("*"),
                "CORS no debe permitir cualquier encabezado"
        );

        // Caso 2: solo se solicita un encabezado prohibido.
        // Spring debe rechazar este preflight.

        HttpResponse<String> respuestaProhibida = preflight(
                puerto(),
                RUTA,
                ORIGEN,
                "POST",
                "x-no-autorizado"
        );

        comprobarCorsRechazado(respuestaProhibida);

        // Ninguna solicitud preflight debe llegar
        // a los servicios de negocio.

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // CORS-10 — SIN ORIGIN, CONTRATOS CONSERVADOS
    // ======================================================

    @Test
    void debeConservarSolicitudesSinOrigin()
            throws Exception {

        HttpResponse<String> errorGet = obtener(
                puerto(),
                RUTA + "/0",
                null
        );

        assertEquals(
                400,
                errorGet.statusCode(),
                errorGet.body()
        );

        assertEquals(
                "",
                cabecera(
                        errorGet,
                        "Access-Control-Allow-Origin"
                )
        );

        prepararCreacion();

        HttpResponse<String> post = publicar(
                puerto(),
                null
        );

        assertEquals(
                201,
                post.statusCode(),
                post.body()
        );

        assertEquals(
                "",
                cabecera(
                        post,
                        "Access-Control-Allow-Origin"
                )
        );

        assertEquals(
                "/api/v1/conciliaciones/41",
                cabecera(post, "Location")
        );

        verifyNoInteractions(servicioConsulta);
    }

    // ======================================================
    // CORS-12 — VALIDACION DE ORIGEN EXTERNO
    // PRUEBA ADICIONAL A LA MATRIZ MINIMA
    // ======================================================

    @Test
    void debeRechazarConfiguracionesDeOrigenInvalidas() {

        String[] invalidos = {
                "",
                " ",
                "*",
                "null",
                "http://localhost:4200,http://127.0.0.1:4200",
                "http://localhost:4200/",
                "http://localhost:4200?x=1",
                "http://localhost:4200#fragmento",
                "ftp://localhost:4200",
                "http://usuario:clave@localhost:4200",
                "http://localhost:0",
                "http://localhost:99999",
                " http://localhost:4200"
        };

        for (String origen : invalidos) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> new CorsLocalConfiguration(origen),
                    "Origen invalido aceptado: " + origen
            );
        }

        assertDoesNotThrow(
                () -> new CorsLocalConfiguration(
                        "http://localhost:4200"
                )
        );

        assertDoesNotThrow(
                () -> new CorsLocalConfiguration(
                        "https://app.ejemplo.com"
                )
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }
}

// ==========================================================
// SEGUNDA CLASE: CORS-11
// CONFIGURACION EXTERNA CONTROLADA
// CONTEXTO SPRING INDEPENDIENTE
// ==========================================================

@EnabledIfSystemProperty(
        named = "conciliayc.cors.real.enabled",
        matches = "true"
)
@SpringBootTest(
        classes = {
                ConciliacionCargaTransporteHttpTest
                        .ConfiguracionTransporte.class,
                CorsLocalConfiguration.class
        },
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.address=127.0.0.1",
                "server.port=0",
                "spring.main.web-application-type=servlet",
                "spring.data.jpa.repositories.enabled=false",
                "spring.data.jdbc.repositories.enabled=false",
                "spring.sql.init.mode=never",
                "CORS_ORIGIN=http://127.0.0.1:4200"
        }
)
class CorsLocalConfigurationOrigenExternoTest {

    @Autowired
    private ServletWebServerApplicationContext contexto;

    @Autowired
    private Environment entorno;

    @MockitoBean
    private ServicioConciliacion servicioConciliacion;

    @MockitoBean
    private ServicioConsultaConciliacion servicioConsulta;

    @BeforeEach
    void comprobarAislamiento() {
        CorsLocalConfigurationTest.verificarAislamiento(
                contexto,
                entorno,
                servicioConciliacion,
                servicioConsulta
        );
    }

    @Test
    void debeAutorizarSoloElOrigenExternoConfigurado()
            throws Exception {

        assertEquals(
                CorsLocalConfigurationTest.EXTERNO,
                entorno.getRequiredProperty("CORS_ORIGIN")
        );

        int puerto = entorno.getRequiredProperty(
                "local.server.port",
                Integer.class
        );

        // El nuevo origen es el unico permitido.
        HttpResponse<String> autorizado =
                CorsLocalConfigurationTest.preflight(
                        puerto,
                        CorsLocalConfigurationTest.RUTA,
                        CorsLocalConfigurationTest.EXTERNO,
                        "POST",
                        "content-type"
                );

        CorsLocalConfigurationTest
                .comprobarPreflightAutorizado(
                        autorizado,
                        CorsLocalConfigurationTest.EXTERNO,
                        "POST",
                        "Content-Type"
                );

        // El origen predeterminado deja de estar autorizado.
        HttpResponse<String> rechazado =
                CorsLocalConfigurationTest.preflight(
                        puerto,
                        CorsLocalConfigurationTest.RUTA,
                        CorsLocalConfigurationTest.ORIGEN,
                        "POST",
                        "content-type"
                );

        CorsLocalConfigurationTest
                .comprobarCorsRechazado(rechazado);

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }
}
