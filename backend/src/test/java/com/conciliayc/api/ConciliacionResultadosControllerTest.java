package com.conciliayc.api;

import com.conciliayc.application.PaginaResultadosLectura;
import com.conciliayc.application.ResultadoConciliacionLectura;
import com.conciliayc.application.ServicioConsultaConciliacion;
import com.conciliayc.domain.model.TipoResultado;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = ConciliacionController.class,
        properties = "spring.main.web-application-type=servlet"
)
@Import(ConciliacionResponseMapper.class)
class ConciliacionResultadosControllerTest {

    private static final String RUTA =
            "/api/v1/conciliaciones/";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ServicioConsultaConciliacion servicioConsulta;

    private static PaginaResultadosLectura paginaVacia(
            int pagina,
            int tamanio,
            long totalElementos,
            int totalPaginas
    ) {
        return new PaginaResultadosLectura(
                List.of(),
                pagina,
                tamanio,
                totalElementos,
                totalPaginas
        );
    }

    private static ResultadoConciliacionLectura.RegistroLectura registro(
            long id,
            String fuente,
            int numeroLinea,
            String textoOriginal,
            String referenciaEnvio,
            LocalDate fechaRegistro,
            Integer unidades,
            String estado,
            String valido,
            String codigoError
    ) {
        return new ResultadoConciliacionLectura.RegistroLectura(
                id,
                fuente,
                numeroLinea,
                textoOriginal,
                referenciaEnvio,
                fechaRegistro,
                unidades,
                estado,
                valido,
                codigoError
        );
    }

    // ======================================================
    // 1. SIN FILTROS Y VALORES PREDETERMINADOS
    // ======================================================

    @Test
    void debeConsultarSinFiltrosYDelegarUnaSolaVez()
            throws Exception {

        when(servicioConsulta.consultarResultados(
                41L, null, null, null
        )).thenReturn(paginaVacia(0, 20, 0, 0));

        mockMvc.perform(
                get(RUTA + "41/resultados")
                        .accept(MediaType.APPLICATION_JSON)
        )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanio").value(20))
                .andExpect(jsonPath("$.totalElementos").value(0))
                .andExpect(jsonPath("$.totalPaginas").value(0));

        verify(servicioConsulta, times(1))
                .consultarResultados(41L, null, null, null);

        verifyNoMoreInteractions(servicioConsulta);
    }

    // ======================================================
    // 2. FILTRO Y PAGINACION EXPLICITOS
    // ======================================================

    @Test
    void debeConvertirEstadoYRespetarPaginacionExplicita()
            throws Exception {

        when(servicioConsulta.consultarResultados(
                41L,
                TipoResultado.DISCREPANTE,
                1,
                5
        )).thenReturn(paginaVacia(1, 5, 0, 0));

        mockMvc.perform(
                get(RUTA + "41/resultados")
                        .param("estado", "DISCREPANTE")
                        .param("pagina", "1")
                        .param("tamanio", "5")
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.tamanio").value(5));

        verify(servicioConsulta).consultarResultados(
                41L,
                TipoResultado.DISCREPANTE,
                1,
                5
        );
    }

    // ======================================================
    // 3. OCHO CATEGORIAS RECONOCIDAS
    // ======================================================

    @Test
    void debeAceptarLasOchoCategoriasDeConciliacion()
            throws Exception {

        when(servicioConsulta.consultarResultados(
                eq(41L),
                any(TipoResultado.class),
                isNull(),
                isNull()
        )).thenReturn(paginaVacia(0, 20, 0, 0));

        for (TipoResultado tipo : TipoResultado.values()) {

            mockMvc.perform(
                    get(RUTA + "41/resultados")
                            .param("estado", tipo.name())
            ).andExpect(status().isOk());

            verify(servicioConsulta).consultarResultados(
                    41L,
                    tipo,
                    null,
                    null
            );
        }

        verifyNoMoreInteractions(servicioConsulta);
    }

    // ======================================================
    // 4. TAMANIOS PERMITIDOS: 1 Y 100
    // ======================================================

    @Test
    void debeAceptarTamaniosUnoYCien()
            throws Exception {

        when(servicioConsulta.consultarResultados(
                eq(41L),
                isNull(),
                eq(0),
                anyInt()
        )).thenAnswer(invocacion -> {
            Integer tamanio = invocacion.getArgument(3);

            return paginaVacia(
                    0,
                    tamanio,
                    0,
                    0
            );
        });

        for (int tamanio : new int[]{1, 100}) {

            mockMvc.perform(
                    get(RUTA + "41/resultados")
                            .param("pagina", "0")
                            .param("tamanio", String.valueOf(tamanio))
            )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tamanio").value(tamanio));

            verify(servicioConsulta).consultarResultados(
                    41L,
                    null,
                    0,
                    tamanio
            );
        }

        verifyNoMoreInteractions(servicioConsulta);
    }

    // ======================================================
    // 5. TAMANIOS INVALIDOS
    // ======================================================

    @Test
    void debeRechazarTamaniosInvalidos()
            throws Exception {

        String[] valores = {
                "0",
                "101",
                "-1",
                "abc",
                "",
                "2147483648"
        };

        for (String valor : valores) {

            mockMvc.perform(
                    get(RUTA + "41/resultados")
                            .param("tamanio", valor)
            ).andExpect(status().isBadRequest());
        }

        verifyNoInteractions(servicioConsulta);
    }

    // ======================================================
    // 6. PAGINAS INVALIDAS
    // ======================================================

    @Test
    void debeRechazarPaginasInvalidas()
            throws Exception {

        String[] valores = {
                "-1",
                "abc",
                "",
                "2147483648"
        };

        for (String valor : valores) {

            mockMvc.perform(
                    get(RUTA + "41/resultados")
                            .param("pagina", valor)
            ).andExpect(status().isBadRequest());
        }

        verifyNoInteractions(servicioConsulta);
    }

    // ======================================================
    // 7. IDENTIFICADORES INVALIDOS
    // ======================================================

    @Test
    void debeRechazarIdentificadoresInvalidos()
            throws Exception {

        String[] ids = {
                "0",
                "-1",
                "abc",
                "999999999999999999999999"
        };

        for (String id : ids) {

            mockMvc.perform(
                    get(RUTA + id + "/resultados")
            ).andExpect(status().isBadRequest());
        }

        verifyNoInteractions(servicioConsulta);
    }

    // ======================================================
    // 8. CATEGORIAS INVALIDAS
    // ======================================================

    @Test
    void debeRechazarCategoriasInvalidas()
            throws Exception {

        String[] categorias = {
                "ENTREGADO",
                "coincidente",
                "",
                "DISCREPANTE ",
                "INVALIDO_X"
        };

        for (String categoria : categorias) {

            mockMvc.perform(
                    get(RUTA + "41/resultados")
                            .param("estado", categoria)
            ).andExpect(status().isBadRequest());
        }

        verifyNoInteractions(servicioConsulta);
    }

    // ======================================================
    // 9. CONCILIACION INEXISTENTE
    // ======================================================

    @Test
    void debeResponder404ParaConciliacionInexistente()
            throws Exception {

        when(servicioConsulta.consultarResultados(
                999L, null, null, null
        )).thenThrow(new NoSuchElementException(
                "ORA-00000: mensaje interno de prueba"
        ));

        mockMvc.perform(
                get(RUTA + "999/resultados")
        )
                .andExpect(status().isNotFound())
                .andExpect(content().string(
                        not(containsString("ORA-00000"))
                ));

        verify(servicioConsulta).consultarResultados(
                999L, null, null, null
        );
    }

    // ======================================================
    // 10. PAGINA FUERA DE RANGO
    // ======================================================

    @Test
    void debeConservarTotalesEnPaginaFueraDeRango()
            throws Exception {

        when(servicioConsulta.consultarResultados(
                41L, null, 20, 2
        )).thenReturn(paginaVacia(20, 2, 9, 5));

        mockMvc.perform(
                get(RUTA + "41/resultados")
                        .param("pagina", "20")
                        .param("tamanio", "2")
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.pagina").value(20))
                .andExpect(jsonPath("$.tamanio").value(2))
                .andExpect(jsonPath("$.totalElementos").value(9))
                .andExpect(jsonPath("$.totalPaginas").value(5));

        verify(servicioConsulta).consultarResultados(
                41L, null, 20, 2
        );
    }

    // ======================================================
    // 11. ASOCIACIONES A/B AUSENTES
    // ======================================================

    @Test
    void debeConservarAsociacionesNulasEnResultadosUnilaterales()
            throws Exception {

        var registroA = registro(
                101L,
                "A",
                3,
                "ENV-0100,2026-10-01,2,ENTREGADO",
                "ENV-0100",
                LocalDate.of(2026, 10, 1),
                2,
                "ENTREGADO",
                "S",
                null
        );

        var registroB = registro(
                102L,
                "B",
                4,
                "ENV-0101,2026-10-02,1,ENTREGADO",
                "ENV-0101",
                LocalDate.of(2026, 10, 2),
                1,
                "ENTREGADO",
                "S",
                null
        );

        var soloA = new ResultadoConciliacionLectura(
                201L,
                TipoResultado.SOLO_A,
                "ENV-0100",
                3,
                null,
                null,
                null,
                registroA,
                null
        );

        var soloB = new ResultadoConciliacionLectura(
                202L,
                TipoResultado.SOLO_B,
                "ENV-0101",
                null,
                4,
                null,
                null,
                null,
                registroB
        );

        var pagina = new PaginaResultadosLectura(
                List.of(soloA, soloB),
                0,
                20,
                2,
                1
        );

        when(servicioConsulta.consultarResultados(
                41L, null, null, null
        )).thenReturn(pagina);

        mockMvc.perform(
                get(RUTA + "41/resultados")
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].tipo")
                        .value("SOLO_A"))
                .andExpect(jsonPath("$.items[0].a.numeroLinea")
                        .value(3))
                .andExpect(jsonPath("$.items[0].a.fechaRegistro")
                        .value("2026-10-01"))
                .andExpect(jsonPath("$.items[0].a.textoOriginal")
                        .doesNotExist())
                .andExpect(jsonPath("$.items[0].b")
                        .value(nullValue()))
                .andExpect(jsonPath("$.items[1].tipo")
                        .value("SOLO_B"))
                .andExpect(jsonPath("$.items[1].a")
                        .value(nullValue()))
                .andExpect(jsonPath("$.items[1].b.numeroLinea")
                        .value(4))
                .andExpect(jsonPath("$.items[1].b.textoOriginal")
                        .doesNotExist());

        verify(servicioConsulta).consultarResultados(
                41L, null, null, null
        );
    }

    // ======================================================
    // 12. CAMPOS DIFERENTES Y MOTIVO
    // ======================================================

    @Test
    void debeConvertirCamposDiferentesSinRecalcular()
            throws Exception {

        var registroA = registro(
                111L,
                "A",
                3,
                "ENV-0200,2026-10-01,1,ENTREGADO",
                "ENV-0200",
                LocalDate.of(2026, 10, 1),
                1,
                "ENTREGADO",
                "S",
                null
        );

        var registroB = registro(
                112L,
                "B",
                3,
                "ENV-0200,2026-10-02,1,PENDIENTE",
                "ENV-0200",
                LocalDate.of(2026, 10, 2),
                1,
                "PENDIENTE",
                "S",
                null
        );

        var discrepancia = new ResultadoConciliacionLectura(
                211L,
                TipoResultado.DISCREPANTE,
                "ENV-0200",
                3,
                3,
                "estado,fecha_registro",
                "Diferencias detectadas",
                registroA,
                registroB
        );

        var pagina = new PaginaResultadosLectura(
                List.of(discrepancia),
                0,
                20,
                1,
                1
        );

        when(servicioConsulta.consultarResultados(
                41L,
                TipoResultado.DISCREPANTE,
                null,
                null
        )).thenReturn(pagina);

        mockMvc.perform(
                get(RUTA + "41/resultados")
                        .param("estado", "DISCREPANTE")
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].tipo")
                        .value("DISCREPANTE"))
                .andExpect(jsonPath("$.items[0].referenciaEnvio")
                        .value("ENV-0200"))
                .andExpect(jsonPath(
                        "$.items[0].camposDiferentes.length()"
                ).value(2))
                .andExpect(jsonPath("$.items[0].camposDiferentes[0]")
                        .value("estado"))
                .andExpect(jsonPath("$.items[0].camposDiferentes[1]")
                        .value("fecha_registro"))
                .andExpect(jsonPath("$.items[0].motivo")
                        .value("Diferencias detectadas"))
                .andExpect(jsonPath("$.items[0].a.estado")
                        .value("ENTREGADO"))
                .andExpect(jsonPath("$.items[0].b.estado")
                        .value("PENDIENTE"))
                .andExpect(jsonPath("$.items[0].a.textoOriginal")
                        .doesNotExist())
                .andExpect(jsonPath("$.items[0].b.textoOriginal")
                        .doesNotExist());

        verify(servicioConsulta).consultarResultados(
                41L,
                TipoResultado.DISCREPANTE,
                null,
                null
        );
    }

    // ======================================================
    // 13. INVALIDOS, NULOS Y LIMITE UNICODE
    // ======================================================

    @Test
    void debeConservarInvalidosYTruncarPorPuntosUnicode()
            throws Exception {

        String emoji = "\uD83D\uDE00";

        // 159 caracteres ASCII + 1 emoji = 160 puntos de codigo.
        String esperado = "X".repeat(159) + emoji;

        String originalLargo =
                esperado + "DESPUES_DEL_LIMITE";

        // Comillas y barra invertida dentro del texto original.
        String originalEspecial =
                "ENV-0300,\"<script>\"\\literal";

        var registroInvalidoA = registro(
                301L,
                "A",
                7,
                originalLargo,
                null,
                null,
                null,
                null,
                "N",
                "FECHA_INVALIDA"
        );

        var registroInvalidoB = registro(
                302L,
                "B",
                8,
                originalEspecial,
                null,
                null,
                null,
                null,
                "N",
                "FECHA_INVALIDA"
        );

        var invalidoA = new ResultadoConciliacionLectura(
                401L,
                TipoResultado.INVALIDO_A,
                null,
                7,
                null,
                null,
                null,
                registroInvalidoA,
                null
        );

        var invalidoB = new ResultadoConciliacionLectura(
                402L,
                TipoResultado.INVALIDO_B,
                null,
                null,
                8,
                null,
                null,
                null,
                registroInvalidoB
        );

        var pagina = new PaginaResultadosLectura(
                List.of(invalidoA, invalidoB),
                0,
                20,
                2,
                1
        );

        when(servicioConsulta.consultarResultados(
                41L, null, null, null
        )).thenReturn(pagina);

        mockMvc.perform(
                get(RUTA + "41/resultados")
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].tipo")
                        .value("INVALIDO_A"))
                .andExpect(jsonPath("$.items[0].referenciaEnvio")
                        .value(nullValue()))
                .andExpect(jsonPath("$.items[0].camposDiferentes")
                        .value(nullValue()))
                .andExpect(jsonPath("$.items[0].filaB")
                        .value(nullValue()))
                .andExpect(jsonPath("$.items[0].b")
                        .value(nullValue()))
                .andExpect(jsonPath("$.items[0].a.numeroLinea")
                        .value(7))
                .andExpect(jsonPath("$.items[0].a.fechaRegistro")
                        .value(nullValue()))
                .andExpect(jsonPath("$.items[0].a.unidades")
                        .value(nullValue()))
                .andExpect(jsonPath("$.items[0].a.estado")
                        .value(nullValue()))
                .andExpect(jsonPath("$.items[0].a.codigoError")
                        .value("FECHA_INVALIDA"))
                .andExpect(jsonPath("$.items[0].a.textoOriginal")
                        .value(esperado))
                .andExpect(jsonPath("$.items[1].tipo")
                        .value("INVALIDO_B"))
                .andExpect(jsonPath("$.items[1].a")
                        .value(nullValue()))
                .andExpect(jsonPath("$.items[1].b.codigoError")
                        .value("FECHA_INVALIDA"))
                .andExpect(jsonPath("$.items[1].b.textoOriginal")
                        .value(originalEspecial));

        verify(servicioConsulta).consultarResultados(
                41L, null, null, null
        );
    }
}
