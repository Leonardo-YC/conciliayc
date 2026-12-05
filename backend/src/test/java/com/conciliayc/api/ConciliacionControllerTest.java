package com.conciliayc.api;

import com.conciliayc.application.DetalleConciliacionLectura;
import com.conciliayc.application.ServicioConsultaConciliacion;
import com.conciliayc.domain.model.TipoResultado;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.NoSuchElementException;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = ConciliacionController.class,
        properties = "spring.main.web-application-type=servlet"
)
@Import(ConciliacionResponseMapper.class)
class ConciliacionControllerTest {

    private static final String RUTA =
            "/api/v1/conciliaciones/";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ServicioConsultaConciliacion servicioConsulta;

    private static DetalleConciliacionLectura detalle(long id) {
        EnumMap<TipoResultado, Long> conteos =
                new EnumMap<>(TipoResultado.class);

        for (TipoResultado tipo : TipoResultado.values()) {
            conteos.put(tipo, 0L);
        }

        conteos.put(TipoResultado.COINCIDENTE, 2L);
        conteos.put(TipoResultado.DISCREPANTE, 2L);
        conteos.put(TipoResultado.SOLO_A, 1L);
        conteos.put(TipoResultado.SOLO_B, 1L);

        return new DetalleConciliacionLectura(
                id,
                LocalDateTime.of(2026, 11, 8, 15, 42, 7),
                "archivo_a.csv",
                "archivo_b.csv",
                "a".repeat(64),
                "b".repeat(64),
                5,
                5,
                "C01-RN-1.0",
                6L,
                conteos
        );
    }

    @Test
    void debeResponder200ConMetadatosCompletos()
            throws Exception {

        when(servicioConsulta.obtenerConciliacion(41L))
                .thenReturn(detalle(41L));

        mockMvc.perform(
                get(RUTA + "41").accept(MediaType.APPLICATION_JSON)
        )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.id").value(41))
                .andExpect(jsonPath("$.nombreA")
                        .value("archivo_a.csv"))
                .andExpect(jsonPath("$.nombreB")
                        .value("archivo_b.csv"))
                .andExpect(jsonPath("$.versionReglas")
                        .value("C01-RN-1.0"))
                .andExpect(jsonPath("$.filasA").value(5))
                .andExpect(jsonPath("$.filasB").value(5))
                .andExpect(jsonPath("$.totalResultados").value(6))
                .andExpect(jsonPath("$.hashA")
                        .value("a".repeat(64)))
                .andExpect(jsonPath("$.hashB")
                        .value("b".repeat(64)));

        verify(servicioConsulta).obtenerConciliacion(41L);
    }

    @Test
    void debeRepresentarLaFechaComoUtcSinAlterarOrigen()
            throws Exception {

        DetalleConciliacionLectura origen = detalle(42L);
        LocalDateTime fechaOriginal = origen.creadaEn();

        when(servicioConsulta.obtenerConciliacion(42L))
                .thenReturn(origen);

        mockMvc.perform(
                get(RUTA + "42").accept(MediaType.APPLICATION_JSON)
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creadaEn")
                        .value("2026-11-08T15:42:07Z"));

        assertEquals(fechaOriginal, origen.creadaEn());
        verify(servicioConsulta).obtenerConciliacion(42L);
    }

    @Test
    void debeIncluirLasOchoCategoriasYConteosCero()
            throws Exception {

        when(servicioConsulta.obtenerConciliacion(43L))
                .thenReturn(detalle(43L));

        mockMvc.perform(
                get(RUTA + "43").accept(MediaType.APPLICATION_JSON)
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteos", aMapWithSize(8)))
                .andExpect(jsonPath("$.conteos.COINCIDENTE").value(2))
                .andExpect(jsonPath("$.conteos.DISCREPANTE").value(2))
                .andExpect(jsonPath("$.conteos.SOLO_A").value(1))
                .andExpect(jsonPath("$.conteos.SOLO_B").value(1))
                .andExpect(jsonPath("$.conteos.AMBIGUA_A").value(0))
                .andExpect(jsonPath("$.conteos.AMBIGUA_B").value(0))
                .andExpect(jsonPath("$.conteos.INVALIDO_A").value(0))
                .andExpect(jsonPath("$.conteos.INVALIDO_B").value(0));

        verify(servicioConsulta).obtenerConciliacion(43L);
    }

    @Test
    void debeResponder404SiLaConciliacionNoExiste()
            throws Exception {

        when(servicioConsulta.obtenerConciliacion(999L))
                .thenThrow(new NoSuchElementException(
                        "Mensaje interno que no debe exponerse"
                ));

        mockMvc.perform(
                get(RUTA + "999").accept(MediaType.APPLICATION_JSON)
        )
                .andExpect(status().isNotFound());

        verify(servicioConsulta).obtenerConciliacion(999L);
    }

    @Test
    void debeResponder400ParaIdsInvalidos()
            throws Exception {

        mockMvc.perform(
                get(RUTA + "0").accept(MediaType.APPLICATION_JSON)
        ).andExpect(status().isBadRequest());

        mockMvc.perform(
                get(RUTA + "-1").accept(MediaType.APPLICATION_JSON)
        ).andExpect(status().isBadRequest());

        mockMvc.perform(
                get(RUTA + "abc").accept(MediaType.APPLICATION_JSON)
        ).andExpect(status().isBadRequest());

        mockMvc.perform(
                get(RUTA + "999999999999999999999999")
                        .accept(MediaType.APPLICATION_JSON)
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(servicioConsulta);
    }

    @Test
    void debeDelegarUnicamenteEnElServicioDeLectura()
            throws Exception {

        when(servicioConsulta.obtenerConciliacion(44L))
                .thenReturn(detalle(44L));

        mockMvc.perform(
                get(RUTA + "44").accept(MediaType.APPLICATION_JSON)
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(44));

        verify(servicioConsulta, times(1))
                .obtenerConciliacion(44L);

        verifyNoMoreInteractions(servicioConsulta);
    }
}
