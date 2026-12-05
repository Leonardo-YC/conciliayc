package com.conciliayc.api;

import com.conciliayc.application.ResumenConciliacionPersistida;
import com.conciliayc.application.ServicioConciliacion;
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
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.method.HandlerMethod;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

// ==========================================================
// E07.4.5.4.3A — CONVIVENCIA API-01 / API-02
//
// Dos controladores reales.
// Dos advices reales.
// Dos servicios simulados con Mockito.
//
// No inicia Oracle, JPA ni Tomcat real.
// No modifica la politica CORS.
// ==========================================================

@WebMvcTest(
        controllers = {
                ConciliacionCargaController.class,
                ConciliacionController.class
        },
        properties = "spring.main.web-application-type=servlet"
)
@Import(ConciliacionResponseMapper.class)
class ConciliacionManejadoresConvivenciaTest {

    private static final String BASE =
            "/api/v1/conciliaciones";

    private static final String MARCADOR_INTERNO =
            "SECRETO_SINTETICO_CONV_NO_REAL";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext contexto;

    @MockitoBean
    private ServicioConciliacion servicioConciliacion;

    @MockitoBean
    private ServicioConsultaConciliacion servicioConsulta;

    // ======================================================
    // AISLAMIENTO Y PRESENCIA REAL DE AMBOS ADVICES
    // ======================================================

    @BeforeEach
    void verificarContextoConvivencia() {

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
                ).length,
                "El advice API-01 no esta registrado"
        );

        assertEquals(
                1,
                contexto.getBeanNamesForType(
                        ConciliacionConsultaExceptionHandler.class
                ).length,
                "El advice GET no esta registrado"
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
                        false, false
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
    }

    // ======================================================
    // UTILIDADES DE VERIFICACION
    // ======================================================

    private static void comprobarControlador(
            MvcResult resultado,
            Class<?> controladorEsperado
    ) {

        HandlerMethod manejador = assertInstanceOf(
                HandlerMethod.class,
                resultado.getHandler(),
                "No se identifico el metodo controlador"
        );

        assertEquals(
                controladorEsperado,
                manejador.getBeanType(),
                "La solicitud llego a otro controlador"
        );
    }

    private static Map<?, ?> leerJson(
            MvcResult resultado
    ) throws Exception {

        String contentType =
                resultado.getResponse().getContentType();

        assertNotNull(
                contentType,
                "Content-Type ausente"
        );

        assertTrue(
                contentType.startsWith("application/json"),
                "Se esperaba respuesta JSON"
        );

        String cuerpo = resultado.getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertFalse(
                cuerpo.isBlank(),
                "Cuerpo JSON vacio"
        );

        assertFalse(
                cuerpo.contains(MARCADOR_INTERNO),
                "Exposicion de diagnostico sintetico"
        );

        assertFalse(cuerpo.contains("jdbc:oracle"));
        assertFalse(cuerpo.contains("java.lang."));
        assertFalse(cuerpo.contains("org.hibernate."));

        Object raiz = JsonPath.read(cuerpo, "$");

        return assertInstanceOf(
                Map.class,
                raiz,
                "La raiz JSON debe ser un objeto"
        );
    }

    private static void comprobarError(
            MvcResult resultado,
            int estado,
            String codigo
    ) throws Exception {

        assertEquals(
                estado,
                resultado.getResponse().getStatus()
        );

        Map<?, ?> json = leerJson(resultado);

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

        String mensaje = assertInstanceOf(
                String.class,
                json.get("mensaje")
        );

        assertFalse(mensaje.isBlank());

        String fecha = assertInstanceOf(
                String.class,
                json.get("fecha")
        );

        assertTrue(fecha.endsWith("Z"));

        assertDoesNotThrow(
                () -> Instant.parse(fecha)
        );

        String traceId = assertInstanceOf(
                String.class,
                json.get("traceId")
        );

        assertDoesNotThrow(
                () -> UUID.fromString(traceId)
        );

        assertInstanceOf(
                List.class,
                json.get("detalles")
        );
    }

    // ======================================================
    // CONV-01 — API-01 CONSERVA ERROR POR ARCHIVOA AUSENTE
    // ======================================================

    @Test
    void conv01Api01ConservaError400()
            throws Exception {

        MockMultipartFile archivoB =
                new MockMultipartFile(
                        "archivoB",
                        "b.csv",
                        "text/csv",
                        csvValido()
                );

        MvcResult resultado = mockMvc.perform(
                multipart(BASE)
                        .file(archivoB)
                        .accept("application/json")
        ).andReturn();

        comprobarControlador(
                resultado,
                ConciliacionCargaController.class
        );

        comprobarError(
                resultado,
                400,
                "HTTP_ARCHIVO_A_FALTANTE"
        );

        assertNotNull(
                resultado.getResolvedException(),
                "La excepcion API-01 no fue resuelta"
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );

        System.out.println(
                "CONV-01 | API01 | http=400 | contrato=OK"
        );
    }

    // ======================================================
    // CONV-02 — API-01 CONSERVA HTTP 201 Y DTO
    // ======================================================

    @Test
    void conv02Api01ConservaPost201()
            throws Exception {

        byte[] a = csvValido();
        byte[] b = csvValido();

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

        MockMultipartFile archivoA =
                new MockMultipartFile(
                        "archivoA",
                        "a.csv",
                        "text/csv",
                        a
                );

        MockMultipartFile archivoB =
                new MockMultipartFile(
                        "archivoB",
                        "b.csv",
                        "text/csv",
                        b
                );

        MvcResult resultado = mockMvc.perform(
                multipart(BASE)
                        .file(archivoA)
                        .file(archivoB)
                        .accept("application/json")
        ).andReturn();

        comprobarControlador(
                resultado,
                ConciliacionCargaController.class
        );

        assertEquals(
                201,
                resultado.getResponse().getStatus()
        );

        assertEquals(
                "/api/v1/conciliaciones/41",
                resultado.getResponse()
                        .getHeader("Location")
        );

        Map<?, ?> json = leerJson(resultado);

        assertEquals(
                Set.of(
                        "id",
                        "versionReglas",
                        "filasA",
                        "filasB",
                        "totalResultados",
                        "conteos"
                ),
                json.keySet()
        );

        assertEquals(
                41,
                ((Number) json.get("id")).intValue()
        );

        assertEquals(
                "C01-RN-1.0",
                json.get("versionReglas")
        );

        assertEquals(
                1,
                ((Number) json.get("filasA")).intValue()
        );

        assertEquals(
                1,
                ((Number) json.get("filasB")).intValue()
        );

        assertEquals(
                1,
                ((Number) json.get("totalResultados"))
                        .intValue()
        );

        Map<?, ?> conteosJson = assertInstanceOf(
                Map.class,
                json.get("conteos")
        );

        assertEquals(
                TipoResultado.values().length,
                conteosJson.size()
        );

        long suma = 0L;

        for (TipoResultado tipo : TipoResultado.values()) {

            Number cantidad = assertInstanceOf(
                    Number.class,
                    conteosJson.get(tipo.name()),
                    "Falta la categoria " + tipo.name()
            );

            long esperado =
                    tipo == TipoResultado.COINCIDENTE ? 1L : 0L;

            assertEquals(
                    esperado,
                    cantidad.longValue(),
                    "Conteo incorrecto para " + tipo.name()
            );

            suma += cantidad.longValue();
        }

        assertEquals(
                ((Number) json.get("totalResultados")).longValue(),
                suma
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

        System.out.println(
                "CONV-02 | API01 | http=201 | contrato=OK"
        );
    }

    // ======================================================
    // CONV-03 — GET CONVERSION LONG CON AMBOS ADVICES
    // ======================================================

    @Test
    void conv03Api02IdNoNumericoConserva400()
            throws Exception {

        MvcResult resultado = mockMvc.perform(
                get(BASE + "/abc")
                        .accept("application/json")
        ).andReturn();

        comprobarControlador(
                resultado,
                ConciliacionController.class
        );

        comprobarError(
                resultado,
                400,
                "HTTP_CONSULTA_INVALIDA"
        );

        verifyNoInteractions(
                servicioConciliacion,
                servicioConsulta
        );

        System.out.println(
                "CONV-03 | API02 | http=400 | contrato=OK"
        );
    }

    // ======================================================
    // CONV-04 — GET INEXISTENTE CONSERVA HTTP 404
    // ======================================================

    @Test
    void conv04Api02InexistenteConserva404()
            throws Exception {

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenThrow(
                        new NoSuchElementException(
                                MARCADOR_INTERNO
                        )
                );

        MvcResult resultado = mockMvc.perform(
                get(BASE + "/41")
                        .accept("application/json")
        ).andReturn();

        comprobarControlador(
                resultado,
                ConciliacionController.class
        );

        comprobarError(
                resultado,
                404,
                "HTTP_CONCILIACION_NO_ENCONTRADA"
        );

        verify(servicioConsulta).obtenerConciliacion(41L);
        verifyNoMoreInteractions(servicioConsulta);
        verifyNoInteractions(servicioConciliacion);

        System.out.println(
                "CONV-04 | API02 | http=404 | contrato=OK"
        );
    }

    // ======================================================
    // DATOS SINTETICOS
    // ======================================================

    private static byte[] csvValido() {

        String contenido =
                "referencia_envio,fecha_registro,unidades,estado\n"
                + "ENV-0001,2026-10-01,1,ENTREGADO\n";

        return contenido.getBytes(StandardCharsets.UTF_8);
    }
}