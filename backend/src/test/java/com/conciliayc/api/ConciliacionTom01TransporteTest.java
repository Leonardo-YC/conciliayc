package com.conciliayc.api;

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
import org.apache.coyote.http11.AbstractHttp11Protocol;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.origin.Origin;
import org.springframework.boot.origin.OriginLookup;
import org.springframework.boot.origin.TextResourceOrigin;
import org.springframework.boot.servlet.autoconfigure.MultipartProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.tomcat.TomcatWebServer;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Environment;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.Resource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// ==========================================================
// E07.4.4.2 — SOPORTE COMUN PARA LOS CONTEXTOS
//
// Esta clase no tiene @SpringBootTest y es abstracta.
// Los metodos @Test se heredan en las clases concretas.
//
// La configuracion de cada contexto esta exclusivamente
// en la anotacion de su clase concreta, salvo TOM-HABITUAL,
// que debe tomar los valores del application.properties real.
// ==========================================================

abstract class ConciliacionTom01BaseComun {

    private static final String RUTA =
            "/api/v1/conciliaciones";

    private static final String ORIGEN_ANGULAR =
            "http://localhost:4200";

    private static final String BOUNDARY =
            "conciliayc-transporte-prueba";

    private static final int MAX_ARCHIVO =
            1_048_576;

    private static final int MAX_SOLICITUD =
            3_145_728;

    private static final int CUERPO_HTTP05 =
            3_326_474;

    private static final HttpClient CLIENTE =
            HttpClient.newBuilder()
                    .version(HttpClient.Version.HTTP_1_1)
                    .connectTimeout(Duration.ofSeconds(5))
                    .build();

    @Autowired
    protected ServletWebServerApplicationContext contexto;

    @Autowired
    protected Environment entorno;

    @Autowired
    protected MultipartProperties multipartProperties;

    @Autowired
    protected MultipartConfigElement multipartConfig;

    @MockitoBean
    protected ServicioConciliacion servicioConciliacion;

    @MockitoBean
    protected ServicioConsultaConciliacion servicioConsulta;

    protected abstract String escenario();

    protected abstract int swallowEsperado();

    protected abstract boolean resolucionDiferidaEsperada();

    protected abstract boolean exigirEntregaContractual();

    // ======================================================
    // AISLAMIENTO Y CONFIGURACION DEL CONECTOR
    // ======================================================

    @BeforeEach
    void comprobarAislamiento() {

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        DataSource.class, false, false
                ).length,
                "PROHIBIDO: DataSource"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        EntityManagerFactory.class, false, false
                ).length,
                "PROHIBIDO: EntityManagerFactory"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        JpaRepository.class, false, false
                ).length,
                "PROHIBIDO: repositorios JPA"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        JdbcTemplate.class, false, false
                ).length,
                "PROHIBIDO: JdbcTemplate"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        PlatformTransactionManager.class,
                        false,
                        false
                ).length,
                "PROHIBIDO: TransactionManager"
        );

        assertEquals(
                0,
                contexto.getBeanNamesForType(
                        com.conciliayc.ConciliaYcApplication.class,
                        false,
                        false
                ).length,
                "PROHIBIDO: aplicacion principal"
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

        assertEquals(
                "127.0.0.1",
                entorno.getRequiredProperty("server.address")
        );

        assertEquals(
                ORIGEN_ANGULAR,
                entorno.getRequiredProperty("CORS_ORIGIN")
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

        // Aislamiento del modo de resolucion multipart:
        // si la propiedad cambia inesperadamente,
        // el test falla en lugar de ejecutar otro escenario.

        assertEquals(
                resolucionDiferidaEsperada(),
                multipartProperties.isResolveLazily(),
                "El contexto cambio su modo de resolucion multipart"
        );

        // Se revisa el servidor real, no solo la propiedad.

        assertEquals(
                swallowEsperado(),
                protocolo().getMaxSwallowSize(),
                "Limite efectivo de descarte inesperado"
        );
    }

    private AbstractHttp11Protocol<?> protocolo() {

        TomcatWebServer servidor = assertInstanceOf(
                TomcatWebServer.class,
                contexto.getWebServer()
        );

        assertTrue(
                servidor.getPort() > 0
                        && servidor.getPort() <= 65535
        );

        Connector[] conectores =
                servidor.getTomcat()
                        .getService()
                        .findConnectors();

        assertEquals(
                1,
                conectores.length,
                "Se esperaba un unico conector"
        );

        Connector conector = conectores[0];

        assertEquals(
                servidor.getPort(),
                conector.getLocalPort()
        );

        AbstractHttp11Protocol<?> resultado =
                assertInstanceOf(
                        AbstractHttp11Protocol.class,
                        conector.getProtocolHandler()
                );

        assertInstanceOf(
                Inet4Address.class,
                resultado.getAddress()
        );

        assertEquals(
                "127.0.0.1",
                resultado.getAddress().getHostAddress()
        );

        return resultado;
    }

    private int puerto() {
        return entorno.getRequiredProperty(
                "local.server.port",
                Integer.class
        );
    }

    // ======================================================
    // GENERADOR MULTIPART
    // MISMA ESTRUCTURA Y BOUNDARY QUE HTTP-05
    // ======================================================

    private record Parte(
            String nombre,
            String nombreArchivo,
            String tipoContenido,
            byte[] contenido
    ) {
    }

    private static byte[] bytes(int longitud) {
        byte[] contenido = new byte[longitud];
        Arrays.fill(contenido, (byte) 'A');
        return contenido;
    }

    private static Parte archivoA(byte[] contenido) {
        return new Parte(
                "archivoA", "a.csv", "text/csv", contenido
        );
    }

    private static Parte archivoB(byte[] contenido) {
        return new Parte(
                "archivoB", "b.csv", "text/csv", contenido
        );
    }

    private static Parte campo(String nombre, byte[] contenido) {
        return new Parte(
                nombre, null, "text/plain", contenido
        );
    }

    private static void escribirAscii(
            ByteArrayOutputStream salida,
            String valor
    ) {
        salida.writeBytes(
                valor.getBytes(StandardCharsets.US_ASCII)
        );
    }

    private static byte[] construirMultipart(Parte... partes) {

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

    private static byte[] solicitudHttp05() {

        byte[] cuerpo = construirMultipart(
                archivoA(bytes(MAX_ARCHIVO)),
                archivoB(bytes(MAX_ARCHIVO)),
                campo(
                        "rellenoPrueba1",
                        bytes(600 * 1024)
                ),
                campo(
                        "rellenoPrueba2",
                        bytes(600 * 1024)
                )
        );

        assertEquals(
                CUERPO_HTTP05,
                cuerpo.length,
                "La solicitud difiere del HTTP-05 existente"
        );

        assertTrue(cuerpo.length > MAX_SOLICITUD);

        return cuerpo;
    }

    // ======================================================
    // ENVIO HTTP Y CLASIFICACION DE RESULTADOS
    // ======================================================

    private HttpRequest solicitud(
            byte[] cuerpo,
            String origen
    ) {

        URI destino = URI.create(
                "http://127.0.0.1:"
                + puerto()
                + RUTA
        );

        HttpRequest.Builder builder =
                HttpRequest.newBuilder(destino)
                        .timeout(Duration.ofSeconds(20))
                        .header(
                                "Accept",
                                "application/json"
                        )
                        .header(
                                "Content-Type",
                                "multipart/form-data; boundary="
                                + BOUNDARY
                        );

        if (origen != null) {
            builder.header("Origin", origen);
        }

        return builder.POST(
                HttpRequest.BodyPublishers.ofByteArray(
                        cuerpo
                )
        ).build();
    }

    private HttpResponse<String> enviar(
        byte[] cuerpo,
        String origen
    ) throws IOException, InterruptedException {

        return CLIENTE.send(
                solicitud(cuerpo, origen),
                HttpResponse.BodyHandlers.ofString(
                        StandardCharsets.UTF_8
                )
        );
    }

    private static String cabecera(
            HttpResponse<String> respuesta,
            String nombre
    ) {
        return respuesta.headers()
                .firstValue(nombre)
                .orElse("");
    }

    private static boolean json413Valido(
            HttpResponse<String> respuesta
    ) {

        if (respuesta.statusCode() != 413) {
            return false;
        }

        if (!cabecera(
                respuesta,
                "Content-Type"
        ).startsWith("application/json")) {
            return false;
        }

        try {
            Map<?, ?> json = JsonPath.read(
                    respuesta.body(),
                    "$"
            );

            if (!json.keySet().equals(
                    Set.of(
                            "codigo",
                            "mensaje",
                            "fecha",
                            "traceId",
                            "detalles"
                    )
            )) {
                return false;
            }

            if (!"HTTP_CARGA_EXCESIVA".equals(
                    json.get("codigo")
            )) {
                return false;
            }

            if (!(json.get("mensaje") instanceof String)
                    || !(json.get("fecha") instanceof String)
                    || !(json.get("traceId") instanceof String)
                    || !(json.get("detalles") instanceof List<?>)) {
                return false;
            }

            if (!((List<?>) json.get("detalles")).isEmpty()) {
                return false;
            }

            Instant.parse((String) json.get("fecha"));

            UUID.fromString(
                    (String) json.get("traceId")
            );

            String cuerpo = respuesta.body();

            return !cuerpo.contains("ORA-")
                    && !cuerpo.contains("SECRETO_INTERNO")
                    && !cuerpo.contains("java.lang.")
                    && !cuerpo.contains("jdbc:oracle");

        } catch (RuntimeException excepcion) {
            return false;
        }
    }

    private record Observacion(
            Integer estadoHttp,
            boolean json413,
            boolean corsAngular,
            boolean credencialesHabilitadas,
            boolean interrupcion,
            String diagnostico
    ) {
    }

    private Observacion observar(
            String caso,
            byte[] cuerpo,
            String origen
    ) throws InterruptedException {

        Observacion observacion;

        try {
            HttpResponse<String> respuesta =
                    enviar(cuerpo, origen);

            boolean corsAngular =
                    ORIGEN_ANGULAR.equals(
                            cabecera(
                                    respuesta,
                                    "Access-Control-Allow-Origin"
                            )
                    );

            boolean credenciales =
                    "true".equalsIgnoreCase(
                            cabecera(
                                    respuesta,
                                    "Access-Control-Allow-Credentials"
                            )
                    );

            observacion = new Observacion(
                    respuesta.statusCode(),
                    json413Valido(respuesta),
                    corsAngular,
                    credenciales,
                    false,
                    "RESPUESTA_HTTP"
            );

        } catch (IOException excepcion) {

            // Una interrupcion de transporte se registra
            // como observacion experimental.
            // No se confunde con una respuesta HTTP 413.

            observacion = new Observacion(
                    null,
                    false,
                    false,
                    false,
                    true,
                    excepcion.getClass().getSimpleName()
            );
        } catch (InterruptedException excepcion) {

            Thread.currentThread().interrupt();
            throw excepcion;
        }

        System.out.printf(
                "TOM01 | contexto=%s | caso=%s "
                + "| bytes=%d | swallow=%d "
                + "| http=%s | json413=%s "
                + "| corsAngular=%s | credenciales=%s "
                + "| interrupcion=%s | diagnostico=%s%n",
                escenario(),
                caso,
                cuerpo.length,
                swallowEsperado(),
                observacion.estadoHttp() == null
                        ? "SIN_RESPUESTA"
                        : observacion.estadoHttp(),
                observacion.json413(),
                observacion.corsAngular(),
                observacion.credencialesHabilitadas(),
                observacion.interrupcion(),
                observacion.diagnostico()
        );

        return observacion;
    }

    private void evaluarRechazo(
            String caso,
            byte[] cuerpo,
            String origen
    ) throws Exception {

        Observacion observacion =
                observar(caso, cuerpo, origen);

        // En cualquier resultado, la carga rechazada
        // no debe ejecutar logica de negocio.

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );

        // TOM-BASE-HISTORICA y TOM-4 historica son
        // observacionales. El registro no se interpreta
        // como conformidad sin inspeccionar sus resultados.

        if (!exigirEntregaContractual()) {
            return;
        }

        // TOM-5 historica, TOM-4-LAZY y TOM-HABITUAL
        // se verifican estrictamente.

        assertFalse(
                observacion.interrupcion(),
                escenario() + " interrumpio el transporte: "
                        + observacion.diagnostico()
        );

        assertEquals(
            Integer.valueOf(413),
            observacion.estadoHttp(),
            escenario() + " no devolvio HTTP 413"
        );

        assertTrue(
                observacion.json413(),
                escenario() + " no devolvio el JSON contractual"
        );

        if (origen != null) {
            assertTrue(
                    observacion.corsAngular(),
                    "El 413 no es legible desde Angular"
            );

            assertFalse(
                    observacion.credencialesHabilitadas(),
                    "CORS no debe habilitar credenciales"
            );
        }
    }

    // ======================================================
    // TOM-CFG — CONECTOR Y LIMITES
    // ======================================================

    @Test
    void debeVerificarConectorYLimites() {

        assertEquals(
                swallowEsperado(),
                protocolo().getMaxSwallowSize()
        );

        assertEquals(
                puerto(),
                contexto.getWebServer().getPort()
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );

        System.out.printf(
                "TOM01 | contexto=%s | conector=OK "
                + "| maxSwallowSize=%d | puerto=%d%n",
                escenario(),
                protocolo().getMaxSwallowSize(),
                puerto()
        );
    }

    // ======================================================
    // TOM-VALIDO — SOLICITUD VALIDA SIN REGRESION
    // ======================================================

    @Test
    void debeAceptarMultipartValido()
            throws Exception {

        byte[] a = bytes(128);
        byte[] b = bytes(64);

        EnumMap<TipoResultado, Long> conteos =
                new EnumMap<>(TipoResultado.class);

        for (TipoResultado tipo : TipoResultado.values()) {
            conteos.put(tipo, 0L);
        }

        conteos.put(TipoResultado.COINCIDENTE, 1L);

        when(servicioConciliacion.ejecutar(
                eq("a.csv"),
                aryEq(a),
                eq("b.csv"),
                aryEq(b)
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

        byte[] cuerpo = construirMultipart(
                archivoA(a),
                archivoB(b)
        );

        HttpResponse<String> respuesta =
                enviar(cuerpo, null);

        assertEquals(
                HttpURLConnection.HTTP_CREATED,
                respuesta.statusCode(),
                respuesta.body()
        );

        assertEquals(
                "/api/v1/conciliaciones/41",
                cabecera(respuesta, "Location")
        );

        assertEquals(
                41,
                ((Number) JsonPath.read(
                        respuesta.body(),
                        "$.id"
                )).intValue()
        );

        verify(servicioConciliacion).ejecutar(
                eq("a.csv"),
                aryEq(a),
                eq("b.csv"),
                aryEq(b)
        );

        verify(servicioConciliacion).versionReglas();

        verifyNoMoreInteractions(servicioConciliacion);
        verifyNoInteractions(servicioConsulta);

        System.out.printf(
                "TOM01 | contexto=%s | caso=VALIDO "
                + "| http=201 | bytes=%d%n",
                escenario(),
                cuerpo.length
        );
    }

    // ======================================================
    // TOM-ARCHIVO — 1 MiB + 1 BYTE
    // ======================================================

    @Test
    void debeEvaluarExcesoIndividual()
            throws Exception {

        byte[] a = bytes(MAX_ARCHIVO + 1);
        byte[] b = bytes(64);

        byte[] cuerpo = construirMultipart(
                archivoA(a),
                archivoB(b)
        );

        assertEquals(
                MAX_ARCHIVO + 1,
                a.length
        );

        assertTrue(cuerpo.length < MAX_SOLICITUD);

        evaluarRechazo(
                "ARCHIVO_1MIB_MAS_1",
                cuerpo,
                null
        );
    }

    // ======================================================
    // TOM-TOTAL — MISMO CUERPO QUE HTTP-05
    // ======================================================

    @Test
    void debeEvaluarExcesoTotal()
            throws Exception {

        evaluarRechazo(
                "TOTAL_HTTP05",
                solicitudHttp05(),
                null
        );
    }

    // ======================================================
    // TOM-ANGULAR — EXCESO TOTAL CON ORIGIN
    // ======================================================

    @Test
    void debeEvaluarExcesoTotalDesdeAngular()
            throws Exception {

        evaluarRechazo(
                "TOTAL_ANGULAR",
                solicitudHttp05(),
                ORIGEN_ANGULAR
        );
    }
}

// ==========================================================
// CONTEXTO 1: TOM-BASE-HISTORICA
//
// Reconstruye de forma explicita el valor predeterminado
// historico de Tomcat (2MB) y la resolucion multipart
// inmediata, para no heredar el application.properties
// actual sin advertirlo.
//
// Las interrupciones de solicitudes excesivas se registran.
// ==========================================================

@EnabledIfSystemProperty(
        named = "conciliayc.tom01.enabled",
        matches = "true"
)
@SpringBootTest(
        classes = {
                ConciliacionCargaTransporteHttpTest
                        .ConfiguracionTransporte.class,
                CorsLocalConfiguration.class
        },
        webEnvironment =
                SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.address=127.0.0.1",
                "server.port=0",
                "server.tomcat.max-swallow-size=2MB",
                "spring.servlet.multipart.resolve-lazily=false",
                "spring.main.web-application-type=servlet",
                "spring.data.jpa.repositories.enabled=false",
                "spring.data.jdbc.repositories.enabled=false",
                "spring.sql.init.mode=never",
                "CORS_ORIGIN=http://localhost:4200"
        }
)
class ConciliacionTom01TransporteTest
        extends ConciliacionTom01BaseComun {

    @Override
    protected String escenario() {
        return "TOM-BASE-HISTORICA";
    }

    @Override
    protected int swallowEsperado() {
        return 2_097_152;
    }

    @Override
    protected boolean resolucionDiferidaEsperada() {
        return false;
    }

    @Override
    protected boolean exigirEntregaContractual() {
        return false;
    }
}

// ==========================================================
// CONTEXTO 2: TOM-4 HISTORICA
//
// 4 MiB y resolucion multipart inmediata, declarados
// solo en el contexto de pruebas.
// Conserva la combinacion historica que entregaba HTTP 413
// sin CORS en la carga excesiva.
// Se recopilan resultados antes de tomar una decision.
// ==========================================================

@EnabledIfSystemProperty(
        named = "conciliayc.tom01.enabled",
        matches = "true"
)
@SpringBootTest(
        classes = {
                ConciliacionCargaTransporteHttpTest
                        .ConfiguracionTransporte.class,
                CorsLocalConfiguration.class
        },
        webEnvironment =
                SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.address=127.0.0.1",
                "server.port=0",
                "server.tomcat.max-swallow-size=4MB",
                "spring.servlet.multipart.resolve-lazily=false",
                "spring.main.web-application-type=servlet",
                "spring.data.jpa.repositories.enabled=false",
                "spring.data.jdbc.repositories.enabled=false",
                "spring.sql.init.mode=never",
                "CORS_ORIGIN=http://localhost:4200"
        }
)
class ConciliacionTom01CuatroMiBTest
        extends ConciliacionTom01BaseComun {

    @Override
    protected String escenario() {
        return "TOM-4";
    }

    @Override
    protected int swallowEsperado() {
        return 4_194_304;
    }

    @Override
    protected boolean resolucionDiferidaEsperada() {
        return false;
    }

    @Override
    protected boolean exigirEntregaContractual() {
        return false;
    }
}

// ==========================================================
// CONTEXTO 3: TOM-5 HISTORICA
//
// 5 MiB y resolucion multipart inmediata, declarados
// solo en el contexto de pruebas.
//
// Se mantiene la prueba estricta
// debeEvaluarExcesoTotalDesdeAngular() con su asercion
// original. Si vuelve a ejecutarse, puede reproducir el
// fallo historico de CORS: es una prueba de diagnostico
// que documenta el problema anterior y no forma parte del
// conjunto que valida produccion.
// ==========================================================

@EnabledIfSystemProperty(
        named = "conciliayc.tom01.enabled",
        matches = "true"
)
@SpringBootTest(
        classes = {
                ConciliacionCargaTransporteHttpTest
                        .ConfiguracionTransporte.class,
                CorsLocalConfiguration.class
        },
        webEnvironment =
                SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.address=127.0.0.1",
                "server.port=0",
                "server.tomcat.max-swallow-size=5MB",
                "spring.servlet.multipart.resolve-lazily=false",
                "spring.main.web-application-type=servlet",
                "spring.data.jpa.repositories.enabled=false",
                "spring.data.jdbc.repositories.enabled=false",
                "spring.sql.init.mode=never",
                "CORS_ORIGIN=http://localhost:4200"
        }
)
class ConciliacionTom01CincoMiBTest
        extends ConciliacionTom01BaseComun {

    @Override
    protected String escenario() {
        return "TOM-5";
    }

    @Override
    protected int swallowEsperado() {
        return 5_242_880;
    }

    @Override
    protected boolean resolucionDiferidaEsperada() {
        return false;
    }

    @Override
    protected boolean exigirEntregaContractual() {
        return true;
    }
}

// ==========================================================
// CONTEXTO 4: TOM-4-LAZY
//
// 4 MiB de descarte y resolucion multipart diferida,
// declarados expresamente en la anotacion de prueba.
// Solo para el experimento E07.4.4.2B.
// ==========================================================

@EnabledIfSystemProperty(
        named = "conciliayc.tom01.enabled",
        matches = "true"
)
@SpringBootTest(
        classes = {
                ConciliacionCargaTransporteHttpTest
                        .ConfiguracionTransporte.class,
                CorsLocalConfiguration.class
        },
        webEnvironment =
                SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.address=127.0.0.1",
                "server.port=0",
                "server.tomcat.max-swallow-size=4MB",
                "spring.servlet.multipart.resolve-lazily=true",
                "spring.main.web-application-type=servlet",
                "spring.data.jpa.repositories.enabled=false",
                "spring.data.jdbc.repositories.enabled=false",
                "spring.sql.init.mode=never",
                "CORS_ORIGIN=http://localhost:4200"
        }
)
class ConciliacionTom01CuatroMiBLazyTest
        extends ConciliacionTom01BaseComun {

    @BeforeEach
    void verificarResolucionDiferida() {
        assertTrue(
                multipartProperties.isResolveLazily(),
                "La resolucion multipart debe ser diferida"
        );
    }

    @Override
    protected String escenario() {
        return "TOM-4-LAZY";
    }

    @Override
    protected int swallowEsperado() {
        return 4_194_304;
    }

    @Override
    protected boolean resolucionDiferidaEsperada() {
        return true;
    }

    @Override
    protected boolean exigirEntregaContractual() {
        return true;
    }

    // ======================================================
    // E07.4.4.2C — COMPATIBILIDAD TOM-4-LAZY
    //
    // Agregar exclusivamente dentro de:
    // ConciliacionTom01CuatroMiBLazyTest
    // ======================================================

    private static final String BOUNDARY_COMPAT =
            "conciliayc-tom01-compat";

    private static final HttpClient CLIENTE_COMPAT =
            HttpClient.newBuilder()
                    .version(HttpClient.Version.HTTP_1_1)
                    .connectTimeout(Duration.ofSeconds(5))
                    .build();

    private int puertoCompatibilidad() {

        assertTrue(
                multipartProperties.isResolveLazily(),
                "La prueba debe utilizar multipart diferido"
        );

        assertEquals(
                "4MB",
                entorno.getRequiredProperty(
                        "server.tomcat.max-swallow-size"
                ),
                "La prueba debe utilizar TOM-4-LAZY"
        );

        return entorno.getRequiredProperty(
                "local.server.port",
                Integer.class
        );
    }

    // ======================================================
    // SOPORTE DE SOLICITUDES MULTIPART SINTETICAS
    // ======================================================

    private HttpResponse<String> enviarMultipartCompatibilidad(
            String cuerpo,
            String origen
    ) throws Exception {

        URI destino = URI.create(
                "http://127.0.0.1:"
                + puertoCompatibilidad()
                + "/api/v1/conciliaciones"
        );

        HttpRequest.Builder builder =
                HttpRequest.newBuilder(destino)
                        .timeout(Duration.ofSeconds(20))
                        .header(
                                "Accept",
                                "application/json"
                        )
                        .header(
                                "Content-Type",
                                "multipart/form-data; boundary="
                                        + BOUNDARY_COMPAT
                        );

        if (origen != null) {
            builder.header("Origin", origen);
        }

        HttpRequest solicitud = builder.POST(
                HttpRequest.BodyPublishers.ofByteArray(
                        cuerpo.getBytes(
                                StandardCharsets.US_ASCII
                        )
                )
        ).build();

        return CLIENTE_COMPAT.send(
                solicitud,
                HttpResponse.BodyHandlers.ofString(
                        StandardCharsets.UTF_8
                )
        );
    }

    private static String multipartConUnaParte(
            String nombreParte,
            String nombreArchivo
    ) {
        return "--" + BOUNDARY_COMPAT + "\r\n"
                + "Content-Disposition: form-data; "
                + "name=\"" + nombreParte + "\"; "
                + "filename=\"" + nombreArchivo + "\"\r\n"
                + "Content-Type: text/csv\r\n"
                + "\r\n"
                + "contenido-sintetico\r\n"
                + "--" + BOUNDARY_COMPAT + "--\r\n";
    }

    private static String multipartMalformado() {
        // Falta el cierre del boundary, como en HTTP-09.
        return "--" + BOUNDARY_COMPAT + "\r\n"
                + "Content-Disposition: form-data; "
                + "name=\"archivoA\"; filename=\"a.csv\"\r\n"
                + "Content-Type: text/csv\r\n"
                + "\r\n"
                + "contenido-incompleto";
    }

    // ======================================================
    // ASERCIONES DE ERROR JSON CONTRACTUAL
    // ======================================================

    private static void comprobarError400Compatibilidad(
            HttpResponse<String> respuesta,
            String... codigosEsperados
    ) {

        assertEquals(
                400,
                respuesta.statusCode(),
                respuesta.body()
        );

        assertTrue(
                respuesta.headers()
                        .firstValue("Content-Type")
                        .orElse("")
                        .startsWith("application/json"),
                "La respuesta debe ser JSON"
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

        assertTrue(
                Arrays.asList(codigosEsperados)
                        .contains(json.get("codigo")),
                "Codigo inesperado: " + json.get("codigo")
        );

        assertTrue(
                json.get("mensaje") instanceof String
        );

        assertFalse(
                ((String) json.get("mensaje")).isBlank()
        );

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

        assertTrue(
                json.get("detalles") instanceof List<?>
        );

        assertTrue(
                ((List<?>) json.get("detalles")).isEmpty()
        );

        assertFalse(
                respuesta.body().contains("ORA-")
        );

        assertFalse(
                respuesta.body().contains("SECRETO_INTERNO")
        );

        assertFalse(
                respuesta.body().contains("java.lang.")
        );

        CorsLocalConfigurationTest
                .comprobarCorsAutorizado(
                        respuesta,
                        CorsLocalConfigurationTest.ORIGEN
                );
    }

    // ======================================================
    // COMPAT-01 — PREFLIGHT ANGULAR AUTORIZADO
    // ======================================================

    @Test
    void compat01DebeAutorizarPreflightAngular()
            throws Exception {

        HttpResponse<String> respuesta =
                CorsLocalConfigurationTest.preflight(
                        puertoCompatibilidad(),
                        CorsLocalConfigurationTest.RUTA,
                        CorsLocalConfigurationTest.ORIGEN,
                        "POST",
                        "content-type,accept"
                );

        CorsLocalConfigurationTest
                .comprobarPreflightAutorizado(
                        respuesta,
                        CorsLocalConfigurationTest.ORIGEN,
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
    // COMPAT-02 — PREFLIGHT ORIGEN NO AUTORIZADO
    // ======================================================

    @Test
    void compat02DebeRechazarPreflightExterno()
            throws Exception {

        HttpResponse<String> respuesta =
                CorsLocalConfigurationTest.preflight(
                        puertoCompatibilidad(),
                        CorsLocalConfigurationTest.RUTA,
                        CorsLocalConfigurationTest.NO_AUTORIZADO,
                        "POST",
                        "content-type"
                );

        assertEquals(
                403,
                respuesta.statusCode(),
                respuesta.body()
        );

        CorsLocalConfigurationTest
                .comprobarCorsRechazado(respuesta);

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // COMPAT-03 — POST DE ORIGEN NO AUTORIZADO
    // ======================================================

    @Test
    void compat03DebeRechazarPostExternoSinNegocio()
            throws Exception {

        HttpResponse<String> respuesta =
                CorsLocalConfigurationTest.publicar(
                        puertoCompatibilidad(),
                        CorsLocalConfigurationTest.NO_AUTORIZADO
                );

        assertEquals(
                403,
                respuesta.statusCode(),
                respuesta.body()
        );

        CorsLocalConfigurationTest
                .comprobarCorsRechazado(respuesta);

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // COMPAT-04 — POST VALIDO SIN ORIGIN
    // ======================================================

    @Test
    void compat04DebeConservarPost201SinOrigin()
            throws Exception {

        puertoCompatibilidad();

        byte[] a =
                "contenido-sintetico-a"
                        .getBytes(StandardCharsets.US_ASCII);

        byte[] b =
                "contenido-sintetico-b"
                        .getBytes(StandardCharsets.US_ASCII);

        EnumMap<TipoResultado, Long> conteos =
                new EnumMap<>(TipoResultado.class);

        for (TipoResultado tipo : TipoResultado.values()) {
            conteos.put(tipo, 0L);
        }

        conteos.put(TipoResultado.COINCIDENTE, 1L);

        when(servicioConciliacion.ejecutar(
                eq("a.csv"),
                aryEq(a),
                eq("b.csv"),
                aryEq(b)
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

        HttpResponse<String> respuesta =
                CorsLocalConfigurationTest.publicar(
                        puertoCompatibilidad(),
                        null
                );

        assertEquals(
                201,
                respuesta.statusCode(),
                respuesta.body()
        );

        assertTrue(
                respuesta.headers()
                        .firstValue("Content-Type")
                        .orElse("")
                        .startsWith("application/json")
        );

        assertEquals(
                "/api/v1/conciliaciones/41",
                respuesta.headers()
                        .firstValue("Location")
                        .orElse(null)
        );

        assertEquals(
                "",
                respuesta.headers()
                        .firstValue("Access-Control-Allow-Origin")
                        .orElse("")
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

        verify(servicioConciliacion).ejecutar(
                eq("a.csv"),
                aryEq(a),
                eq("b.csv"),
                aryEq(b)
        );

        verify(servicioConciliacion).versionReglas();

        verifyNoMoreInteractions(servicioConciliacion);
        verifyNoInteractions(servicioConsulta);
    }

    // ======================================================
    // COMPAT-05 — MULTIPART MAL FORMADO
    // ======================================================

    @Test
    void compat05DebeConservarMultipartMalformado400()
            throws Exception {

        HttpResponse<String> respuesta =
                enviarMultipartCompatibilidad(
                        multipartMalformado(),
                        CorsLocalConfigurationTest.ORIGEN
                );

        // Se conservan las clasificaciones admitidas
        // por el escenario HTTP-09 existente.
        comprobarError400Compatibilidad(
                respuesta,
                "HTTP_MULTIPART_INVALIDO",
                "HTTP_ARCHIVO_A_FALTANTE",
                "HTTP_ARCHIVO_B_FALTANTE"
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // COMPAT-06 — FALTA ARCHIVOA
    // ======================================================

    @Test
    void compat06DebeRechazarArchivoAAusente()
            throws Exception {

        HttpResponse<String> respuesta =
                enviarMultipartCompatibilidad(
                        multipartConUnaParte(
                                "archivoB",
                                "b.csv"
                        ),
                        CorsLocalConfigurationTest.ORIGEN
                );

        comprobarError400Compatibilidad(
                respuesta,
                "HTTP_ARCHIVO_A_FALTANTE"
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    // ======================================================
    // COMPAT-07 — FALTA ARCHIVOB
    // ======================================================

    @Test
    void compat07DebeRechazarArchivoBAusente()
            throws Exception {

        HttpResponse<String> respuesta =
                enviarMultipartCompatibilidad(
                        multipartConUnaParte(
                                "archivoA",
                                "a.csv"
                        ),
                        CorsLocalConfigurationTest.ORIGEN
                );

        comprobarError400Compatibilidad(
                respuesta,
                "HTTP_ARCHIVO_B_FALTANTE"
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

}

// ==========================================================
// CONTEXTO 5: TOM-HABITUAL
//
// E07.4.4.4 — Validacion de la configuracion habitual.
//
// Demuestra que server.tomcat.max-swallow-size y
// spring.servlet.multipart.resolve-lazily se cargan del
// application.properties real, sin sobrescrituras de prueba.
//
// La anotacion NO declara:
//   - server.tomcat.max-swallow-size
//   - spring.servlet.multipart.resolve-lazily
//   - server.address
//
// Reutiliza ConfiguracionTransporte para mantener JDBC/JPA
// excluidos y no iniciar la aplicacion principal con Oracle.
// ==========================================================

@EnabledIfSystemProperty(
        named = "conciliayc.tom01.enabled",
        matches = "true"
)
@SpringBootTest(
        classes = {
                ConciliacionCargaTransporteHttpTest
                        .ConfiguracionTransporte.class,
                CorsLocalConfiguration.class
        },
        webEnvironment =
                SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.port=0",
                "spring.main.web-application-type=servlet",
                "spring.data.jpa.repositories.enabled=false",
                "spring.data.jdbc.repositories.enabled=false",
                "spring.sql.init.mode=never",
                "CORS_ORIGIN=http://localhost:4200"
        }
)
class ConciliacionTom01ConfiguracionHabitualTest
        extends ConciliacionTom01BaseComun {

    @Override
    protected String escenario() {
        return "TOM-HABITUAL";
    }

    @Override
    protected int swallowEsperado() {
        return 4_194_304;
    }

    @Override
    protected boolean resolucionDiferidaEsperada() {
        return true;
    }

    @Override
    protected boolean exigirEntregaContractual() {
        return true;
    }

    // ======================================================
    // ORIGEN DE LAS PROPIEDADES
    //
    // Comprueba que los valores efectivos proceden del
    // application.properties habitual y no de una propiedad
    // de prueba ni de otra fuente.
    // ======================================================

    @Test
    void debeCargarPropiedadesDesdeApplicationProperties()
            throws IOException {

        ConfigurableEnvironment configurable =
                assertInstanceOf(
                        ConfigurableEnvironment.class,
                        entorno
                );

        comprobarOrigenApplicationProperties(
                configurable,
                "server.tomcat.max-swallow-size",
                "4MB"
        );

        comprobarOrigenApplicationProperties(
                configurable,
                "spring.servlet.multipart.resolve-lazily",
                "true"
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );
    }

    @SuppressWarnings("unchecked")
    private static void comprobarOrigenApplicationProperties(
            ConfigurableEnvironment entorno,
            String propiedad,
            String valorEsperado
    ) throws IOException {

        // La primera fuente (por precedencia) que contiene
        // la propiedad es la que determina su valor efectivo.
        // Se omite la vista adjunta "configurationProperties",
        // que solo replica las demas fuentes.

        PropertySource<?> efectiva = null;

        for (PropertySource<?> fuente
                : entorno.getPropertySources()) {

            if ("configurationProperties".equals(fuente.getName())) {
                continue;
            }

            if (fuente.containsProperty(propiedad)) {
                efectiva = fuente;
                break;
            }
        }

        assertNotNull(
                efectiva,
                "Ninguna fuente define " + propiedad
        );

        assertEquals(
                valorEsperado,
                String.valueOf(efectiva.getProperty(propiedad)),
                "Valor inesperado de " + propiedad
        );

        OriginLookup<String> consulta =
                (OriginLookup<String>) assertInstanceOf(
                        OriginLookup.class,
                        efectiva,
                        propiedad
                                + " no procede de una fuente con origen: "
                                + efectiva.getName()
                );

        Origin origen = consulta.getOrigin(propiedad);

        TextResourceOrigin origenTexto =
                assertInstanceOf(
                        TextResourceOrigin.class,
                        origen,
                        propiedad
                                + " no procede de un recurso de texto: "
                                + efectiva.getName()
                );

        Resource recurso = origenTexto.getResource();

        assertNotNull(
                recurso,
                "Recurso de origen ausente para " + propiedad
        );

        assertEquals(
                "application.properties",
                recurso.getFilename(),
                propiedad + " no procede de application.properties"
        );

        // Debe ser el application.properties de produccion,
        // no una copia en src/test/resources.

        String url = recurso.getURL().toString();

        assertFalse(
                url.contains("test-classes"),
                propiedad + " procede de un recurso de prueba: "
                        + url
        );

        System.out.printf(
                "TOM01 | contexto=TOM-HABITUAL | origen=OK "
                + "| propiedad=%s | valor=%s "
                + "| recurso=%s | posicion=%s%n",
                propiedad,
                valorEsperado,
                url,
                origenTexto.getLocation()
        );
    }
}
