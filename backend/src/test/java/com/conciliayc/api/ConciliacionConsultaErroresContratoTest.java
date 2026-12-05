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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

// ==========================================================
// E07.4.5.2 — CARACTERIZACION DE ERRORES GET
//
// CHAR-01 a CHAR-06.
// Pruebas observacionales del comportamiento actual.
//
// NO implementa el contrato nuevo.
// NO inicia Tomcat, Oracle ni JPA real.
// NO modifica el manejador de API-01.
// ==========================================================

@WebMvcTest(
        controllers = ConciliacionController.class,
        properties = "spring.main.web-application-type=servlet"
)
@Import(ConciliacionResponseMapper.class)
class ConciliacionConsultaErroresContratoTest {

    private static final String BASE =
            "/api/v1/conciliaciones";

    private static final String DIAGNOSTICO_SINTETICO =
            "SECRETO_SINTETICO_NO_REAL_TOMAR_SOLO_COMO_PRUEBA";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext contexto;

    @MockitoBean
    private ServicioConsultaConciliacion servicioConsulta;

    // ======================================================
    // AISLAMIENTO
    // ======================================================

    @BeforeEach
    void comprobarAislamiento() {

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
                "El advice existente debe participar en la prueba"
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
    // REPRESENTACION DE LA OBSERVACION
    // ======================================================

    private record Observacion(
            Integer estadoHttp,
            Exception excepcionPropagada
    ) {

        boolean tieneRespuesta() {
            return estadoHttp != null;
        }

        boolean tieneExcepcionPropagada() {
            return excepcionPropagada != null;
        }
    }

    // ======================================================
    // IDENTIFICACION DE EXCEPCIONES
    // ======================================================

    private static boolean contieneCausa(
            Throwable excepcion,
            Class<? extends Throwable> tipo
    ) {

        Throwable actual = excepcion;
        int niveles = 0;

        while (actual != null && niveles < 32) {

            if (tipo.isInstance(actual)) {
                return true;
            }

            Throwable siguiente = actual.getCause();

            if (siguiente == actual) {
                break;
            }

            actual = siguiente;
            niveles++;
        }

        return false;
    }

    private static String cadenaTipos(Throwable excepcion) {

        if (excepcion == null) {
            return "NINGUNA";
        }

        List<String> tipos = new ArrayList<>();

        Throwable actual = excepcion;
        int niveles = 0;

        while (actual != null && niveles < 32) {

            tipos.add(
                    actual.getClass().getSimpleName()
            );

            Throwable siguiente = actual.getCause();

            if (siguiente == actual) {
                break;
            }

            actual = siguiente;
            niveles++;
        }

        return String.join(" -> ", tipos);
    }

    // ======================================================
    // INSPECCION DEL JSON SIN EXIGIR UN CONTRATO NUEVO
    // ======================================================

    private static String describirJson(String cuerpo) {

        if (cuerpo == null || cuerpo.isBlank()) {
            return "AUSENTE";
        }

        try {
            Object objeto = JsonPath.read(
                    cuerpo,
                    "$"
            );

            if (objeto instanceof Map<?, ?> mapa) {

                Set<String> campos = mapa.keySet()
                        .stream()
                        .map(String::valueOf)
                        .collect(Collectors.toSet());

                List<String> ordenados =
                        new ArrayList<>(campos);

                Collections.sort(ordenados);

                return "OBJETO:" + ordenados;
            }

            return "JSON_NO_OBJETO";

        } catch (RuntimeException excepcion) {
            return "NO_JSON";
        }
    }

    private static String mostrarCuerpo(String cuerpo) {

        if (cuerpo == null || cuerpo.isEmpty()) {
            return "(vacio)";
        }

        // Representacion en una sola linea.
        // No se corrige ni transforma el JSON observado.

        String visible = cuerpo
                .replace("\r", "\\r")
                .replace("\n", "\\n");

        if (visible.length() > 4096) {
            return visible.substring(0, 4096)
                    + "...[TRUNCADO]";
        }

        return visible;
    }

    // ======================================================
    // EJECUCION OBSERVACIONAL MOCKMVC
    // ======================================================

    private Observacion observar(
            String identificador,
            MockHttpServletRequestBuilder peticion
    ) {

        MvcResult resultado;

        try {
            resultado = mockMvc.perform(peticion)
                    .andReturn();

        } catch (Exception excepcion) {

            // No se inventa un HTTP 500 ni 503:
            // MockMvc propago una excepcion.

            System.out.printf(
                    "CHAR | caso=%s "
                    + "| resultado=EXCEPCION_PROPAGADA "
                    + "| http=SIN_RESPUESTA "
                    + "| contentType=NO_DISPONIBLE "
                    + "| json=NO_DISPONIBLE "
                    + "| excepciones=%s%n",
                    identificador,
                    cadenaTipos(excepcion)
            );

            return new Observacion(
                    null,
                    excepcion
            );
        }

        int estado = resultado.getResponse()
                .getStatus();

        String tipoContenido = resultado.getResponse()
                .getContentType();

        String cuerpo;

        try {
            cuerpo = resultado.getResponse()
                    .getContentAsString(StandardCharsets.UTF_8);
        }
        catch (java.io.UnsupportedEncodingException excepcion) {
            throw new AssertionError(
                    "No se pudo decodificar el cuerpo HTTP observado",
                    excepcion
            );
        }

        Exception resuelta =
                resultado.getResolvedException();

        String descripcionJson =
                describirJson(cuerpo);

        boolean textoSinteticoVisible =
                cuerpo.contains(DIAGNOSTICO_SINTETICO);

        System.out.printf(
                "CHAR | caso=%s "
                + "| resultado=RESPUESTA_HTTP "
                + "| http=%d "
                + "| contentType=%s "
                + "| json=%s "
                + "| excepcionResuelta=%s "
                + "| diagnosticoSinteticoVisible=%s "
                + "| cuerpo=%s%n",
                identificador,
                estado,
                tipoContenido == null
                        ? "AUSENTE"
                        : tipoContenido,
                descripcionJson,
                cadenaTipos(resuelta),
                textoSinteticoVisible,
                mostrarCuerpo(cuerpo)
        );

        return new Observacion(
                estado,
                null
        );
    }

    // ======================================================
    // ASERCIONES DE CARACTERIZACION
    // ======================================================

    private static void exigirEstadoConocido(
            Observacion observacion,
            int estadoEsperado
    ) {

        assertFalse(
                observacion.tieneExcepcionPropagada(),
                "El caso conocido propago una excepcion"
        );

        assertTrue(
                observacion.tieneRespuesta(),
                "No se obtuvo respuesta HTTP"
        );

        assertEquals(
                Integer.valueOf(estadoEsperado),
                observacion.estadoHttp()
        );
    }

    private static void exigirFalloSimuladoObservado(
            Observacion observacion,
            Class<? extends Throwable> tipoEsperado
    ) {

        if (observacion.tieneExcepcionPropagada()) {

            assertTrue(
                    contieneCausa(
                            observacion.excepcionPropagada(),
                            tipoEsperado
                    ),
                    "Se propago una excepcion ajena "
                            + "al fallo simulado: "
                            + cadenaTipos(
                                    observacion.excepcionPropagada()
                            )
            );

            return;
        }

        assertTrue(
                observacion.tieneRespuesta(),
                "No existe respuesta ni excepcion registrada"
        );

        // No impone de antemano HTTP 500 ni 503.
        // Solo impide clasificar un fallo de servicio
        // como una respuesta exitosa.

        assertTrue(
                observacion.estadoHttp() >= 400,
                "Un fallo simulado produjo una respuesta exitosa: "
                        + observacion.estadoHttp()
        );
    }

    // ======================================================
    // CHAR-01 — API-02 ID CERO
    // ======================================================

    @Test
    void char01DebeCaracterizarIdCero() {

        Observacion observacion = observar(
                "CHAR-01",
                get(BASE + "/0")
                        .accept("application/json")
        );

        exigirEstadoConocido(
                observacion,
                400
        );

        verifyNoInteractions(servicioConsulta);
    }

    // ======================================================
    // CHAR-02 — API-02 ID NO NUMERICO
    // ======================================================

    @Test
    void char02DebeCaracterizarIdNoNumerico() {

        Observacion observacion = observar(
                "CHAR-02",
                get(BASE + "/abc")
                        .accept("application/json")
        );

        exigirEstadoConocido(
                observacion,
                400
        );

        verifyNoInteractions(servicioConsulta);
    }

    // ======================================================
    // CHAR-03 — API-02 INDISPONIBILIDAD SINTETICA
    // ======================================================

    @Test
    void char03DebeCaracterizarFalloConexionApi02() {

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenThrow(
                        new DataAccessResourceFailureException(
                                DIAGNOSTICO_SINTETICO
                        )
                );

        Observacion observacion = observar(
                "CHAR-03",
                get(BASE + "/41")
                        .accept("application/json")
        );

        exigirFalloSimuladoObservado(
                observacion,
                DataAccessResourceFailureException.class
        );

        verify(servicioConsulta, times(1))
                .obtenerConciliacion(41L);

        verifyNoMoreInteractions(servicioConsulta);
    }

    // ======================================================
    // CHAR-04 — API-03 INDISPONIBILIDAD SINTETICA
    // ======================================================

    @Test
    void char04DebeCaracterizarFalloConexionApi03() {

        when(servicioConsulta.consultarResultados(
                eq(41L),
                nullable(TipoResultado.class),
                nullable(Integer.class),
                nullable(Integer.class)
        )).thenThrow(
                new DataAccessResourceFailureException(
                        DIAGNOSTICO_SINTETICO
                )
        );

        Observacion observacion = observar(
                "CHAR-04",
                get(BASE + "/41/resultados")
                        .accept("application/json")
        );

        exigirFalloSimuladoObservado(
                observacion,
                DataAccessResourceFailureException.class
        );

        verify(servicioConsulta, times(1))
                .consultarResultados(
                        eq(41L),
                        nullable(TipoResultado.class),
                        nullable(Integer.class),
                        nullable(Integer.class)
                );

        verifyNoMoreInteractions(servicioConsulta);
    }

    // ======================================================
    // CHAR-05 — EXCEPCION INESPERADA API-02
    // ======================================================

    @Test
    void char05DebeCaracterizarFalloInesperado() {

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenThrow(
                        new IllegalStateException(
                                DIAGNOSTICO_SINTETICO
                        )
                );

        Observacion observacion = observar(
                "CHAR-05",
                get(BASE + "/41")
                        .accept("application/json")
        );

        exigirFalloSimuladoObservado(
                observacion,
                IllegalStateException.class
        );

        verify(servicioConsulta, times(1))
                .obtenerConciliacion(41L);

        verifyNoMoreInteractions(servicioConsulta);
    }

    // ======================================================
    // CHAR-06 — AMBOS GET DEVUELVEN 404
    // ======================================================

    @Test
    void char06DebeCaracterizarInexistenciaApi02YApi03() {

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenThrow(
                        new NoSuchElementException(
                                "Conciliacion sintetica inexistente"
                        )
                );

        when(servicioConsulta.consultarResultados(
                eq(41L),
                nullable(TipoResultado.class),
                nullable(Integer.class),
                nullable(Integer.class)
        )).thenThrow(
                new NoSuchElementException(
                        "Resultados sinteticos inexistentes"
                )
        );

        Observacion api02 = observar(
                "CHAR-06-API02",
                get(BASE + "/41")
                        .accept("application/json")
        );

        Observacion api03 = observar(
                "CHAR-06-API03",
                get(BASE + "/41/resultados")
                        .accept("application/json")
        );

        exigirEstadoConocido(api02, 404);
        exigirEstadoConocido(api03, 404);

        verify(servicioConsulta, times(1))
                .obtenerConciliacion(41L);

        verify(servicioConsulta, times(1))
                .consultarResultados(
                        eq(41L),
                        nullable(TipoResultado.class),
                        nullable(Integer.class),
                        nullable(Integer.class)
                );

        verifyNoMoreInteractions(servicioConsulta);
    }
}
