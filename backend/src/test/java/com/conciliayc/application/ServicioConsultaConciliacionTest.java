package com.conciliayc.application;

import com.conciliayc.domain.model.TipoResultado;
import com.conciliayc.persistence.entity.ConciliacionEntity;
import com.conciliayc.persistence.entity.RegistroEntity;
import com.conciliayc.persistence.entity.ResultadoEntity;
import com.conciliayc.persistence.repository.ConciliacionJpaRepository;
import com.conciliayc.persistence.repository.ResultadoJpaRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ServicioConsultaConciliacionTest {

    @Mock
    private ConciliacionJpaRepository conciliacionRepository;

    @Mock
    private ResultadoJpaRepository resultadoRepository;

    private ServicioConsultaConciliacion servicio;

    @BeforeEach
    void preparar() {
        servicio = new ServicioConsultaConciliacion(
                conciliacionRepository,
                resultadoRepository
        );
    }

    private static ConciliacionEntity conciliacion(long id) {
        ConciliacionEntity entidad = new ConciliacionEntity();

        ReflectionTestUtils.setField(entidad, "id", id);

        entidad.setCreadaEn(
                LocalDateTime.of(2026, 11, 8, 10, 30)
        );
        entidad.setNombreA("archivo_a.csv");
        entidad.setNombreB("archivo_b.csv");
        entidad.setHashA("a".repeat(64));
        entidad.setHashB("b".repeat(64));
        entidad.setFilasA(3);
        entidad.setFilasB(2);
        entidad.setVersionReglas("C01-RN-1.0");

        return entidad;
    }

    private static RegistroEntity registro(
            long id,
            String fuente,
            int numeroLinea,
            String referencia
    ) {
        RegistroEntity entidad = new RegistroEntity();

        ReflectionTestUtils.setField(entidad, "id", id);

        entidad.setFuente(fuente);
        entidad.setNumeroLinea(numeroLinea);
        entidad.setReferenciaEnvio(referencia);
        entidad.setTextoOriginal(
                referencia + ",2026-10-01,1,ENTREGADO"
        );
        entidad.setFechaRegistro(LocalDate.of(2026, 10, 1));
        entidad.setUnidades(1);
        entidad.setEstado("ENTREGADO");
        entidad.setValido("S");

        return entidad;
    }

    private static ResultadoEntity resultado(
            long id,
            String tipo,
            String camposDiferentes
    ) {
        ResultadoEntity entidad = new ResultadoEntity();

        ReflectionTestUtils.setField(entidad, "id", id);

        entidad.setTipo(tipo);
        entidad.setCamposDiferentes(camposDiferentes);

        return entidad;
    }

    @Test
    void debeRecuperarMetadatosYCompletarCategoriasConCero() {
        when(conciliacionRepository.findById(41L))
                .thenReturn(Optional.of(conciliacion(41L)));

        when(resultadoRepository.contarPorTipo(41L))
                .thenReturn(List.<Object[]>of(
                        new Object[]{"COINCIDENTE", 2L},
                        new Object[]{"DISCREPANTE", 1L}
                ));

        DetalleConciliacionLectura detalle =
                servicio.obtenerConciliacion(41L);

        assertEquals(41L, detalle.id());
        assertEquals("archivo_a.csv", detalle.nombreA());
        assertEquals("archivo_b.csv", detalle.nombreB());
        assertEquals("a".repeat(64), detalle.hashA());
        assertEquals("C01-RN-1.0", detalle.versionReglas());
        assertEquals(3, detalle.filasA());
        assertEquals(2, detalle.filasB());
        assertEquals(3L, detalle.totalResultados());

        assertEquals(
                TipoResultado.values().length,
                detalle.conteos().size()
        );

        assertEquals(
                2L,
                detalle.conteos().get(TipoResultado.COINCIDENTE)
        );

        assertEquals(
                1L,
                detalle.conteos().get(TipoResultado.DISCREPANTE)
        );

        assertEquals(
                0L,
                detalle.conteos().get(TipoResultado.INVALIDO_A)
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> detalle.conteos().put(
                        TipoResultado.SOLO_A, 99L
                )
        );

        verify(resultadoRepository).contarPorTipo(41L);
    }

    @Test
    void debeDistinguirConciliacionInexistente() {
        when(conciliacionRepository.findById(999L))
                .thenReturn(Optional.empty());

        when(conciliacionRepository.existsById(999L))
                .thenReturn(false);

        assertThrows(
                NoSuchElementException.class,
                () -> servicio.obtenerConciliacion(999L)
        );

        assertThrows(
                NoSuchElementException.class,
                () -> servicio.consultarResultados(
                        999L, null, 0, 20
                )
        );

        verifyNoInteractions(resultadoRepository);
    }

    @Test
    void debeRechazarParametrosInvalidosAntesDeConsultar() {
        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.obtenerConciliacion(0L)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.consultarResultados(
                        -1L, null, 0, 20
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.consultarResultados(
                        41L, null, -1, 20
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.consultarResultados(
                        41L, null, 0, 0
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.consultarResultados(
                        41L, null, 0, 101
                )
        );

        verifyNoInteractions(
                conciliacionRepository,
                resultadoRepository
        );
    }

    @Test
    void debeConsultarPaginaFiltradaConRegistrosAB() {
        when(conciliacionRepository.existsById(41L))
                .thenReturn(true);

        RegistroEntity a = registro(
                101L, "A", 3, "ENV-0400"
        );

        RegistroEntity b = registro(
                102L, "B", 4, "ENV-0400"
        );

        ResultadoEntity entidad = resultado(
                201L, "DISCREPANTE", "unidades"
        );

        entidad.setRegistroA(a);
        entidad.setRegistroB(b);

        when(resultadoRepository.consultarPagina(
                eq(41L),
                eq("DISCREPANTE"),
                any(Pageable.class)
        )).thenReturn(
                new PageImpl<>(
                        List.<Object[]>of(
                                new Object[]{entidad, a, b}
                        ),
                        PageRequest.of(0, 1),
                        2L
                )
        );

        PaginaResultadosLectura pagina =
                servicio.consultarResultados(
                        41L,
                        TipoResultado.DISCREPANTE,
                        0,
                        1
                );

        assertEquals(0, pagina.pagina());
        assertEquals(1, pagina.tamanio());
        assertEquals(2L, pagina.totalElementos());
        assertEquals(2, pagina.totalPaginas());
        assertEquals(1, pagina.items().size());

        ResultadoConciliacionLectura item =
                pagina.items().get(0);

        assertEquals(TipoResultado.DISCREPANTE, item.tipo());
        assertEquals("ENV-0400", item.referenciaEnvio());
        assertEquals("unidades", item.camposDiferentes());

        assertEquals(3, item.filaA());
        assertEquals(4, item.filaB());

        assertEquals(101L, item.a().id());
        assertEquals(102L, item.b().id());

        assertEquals("ENTREGADO", item.a().estado());
        assertEquals("ENTREGADO", item.b().estado());

        verify(resultadoRepository).consultarPagina(
                eq(41L),
                eq("DISCREPANTE"),
                argThat(p ->
                        p.getPageNumber() == 0
                        && p.getPageSize() == 1
                )
        );
    }

    @Test
    void debeConservarInvalidosYAsociacionNula() {
        when(conciliacionRepository.existsById(41L))
                .thenReturn(true);

        RegistroEntity invalido = new RegistroEntity();

        ReflectionTestUtils.setField(
                invalido, "id", 150L
        );

        invalido.setFuente("A");
        invalido.setNumeroLinea(7);
        invalido.setTextoOriginal(
                "ENV-0500,2026-02-30,1,ENTREGADO"
        );
        invalido.setValido("N");
        invalido.setErrorCodigo("FECHA_INVALIDA");

        ResultadoEntity entidad = resultado(
                250L, "INVALIDO_A", null
        );

        entidad.setRegistroA(invalido);

        when(resultadoRepository.consultarPagina(
                eq(41L),
                eq("INVALIDO_A"),
                any(Pageable.class)
        )).thenReturn(
                new PageImpl<>(
                        List.<Object[]>of(
                                new Object[]{entidad, invalido, null}
                        ),
                        PageRequest.of(0, 20),
                        1L
                )
        );

        PaginaResultadosLectura pagina =
                servicio.consultarResultados(
                        41L,
                        TipoResultado.INVALIDO_A,
                        0,
                        20
                );

        ResultadoConciliacionLectura item =
                pagina.items().get(0);

        assertEquals(TipoResultado.INVALIDO_A, item.tipo());
        assertNull(item.referenciaEnvio());
        assertNull(item.camposDiferentes());
        assertNull(item.motivo());
        assertNull(item.filaB());
        assertNull(item.b());

        assertNotNull(item.a());
        assertEquals("N", item.a().valido());
        assertEquals(
                "FECHA_INVALIDA",
                item.a().codigoError()
        );

        assertNull(item.a().referenciaEnvio());
        assertNull(item.a().fechaRegistro());
        assertNull(item.a().unidades());
        assertNull(item.a().estado());

        assertEquals(
                "ENV-0500,2026-02-30,1,ENTREGADO",
                item.a().textoOriginal()
        );
    }

    @Test
    void debeAplicarValoresPredeterminadosYPaginaVacia() {
        when(conciliacionRepository.existsById(41L))
                .thenReturn(true);

        when(resultadoRepository.consultarPagina(
                eq(41L),
                isNull(),
                any(Pageable.class)
        )).thenReturn(
                new PageImpl<>(
                        List.<Object[]>of(),
                        PageRequest.of(0, 20),
                        0L
                )
        );

        PaginaResultadosLectura pagina =
                servicio.consultarResultados(
                        41L, null, null, null
                );

        assertEquals(0, pagina.pagina());
        assertEquals(20, pagina.tamanio());
        assertEquals(0L, pagina.totalElementos());
        assertEquals(0, pagina.totalPaginas());
        assertTrue(pagina.items().isEmpty());

        verify(resultadoRepository).consultarPagina(
                eq(41L),
                isNull(),
                argThat(p ->
                        p.getPageNumber() == 0
                        && p.getPageSize() == 20
                )
        );
    }

    @Test
    void debeMantenerUltimoDesplazamientoRepresentableConTamanio100() {
        when(conciliacionRepository.existsById(41L)).thenReturn(true);
        PageRequest solicitud = PageRequest.of(21_474_836, 100);
        assertEquals(2_147_483_600L, solicitud.getOffset());
        when(resultadoRepository.consultarPagina(41L, null, solicitud))
                .thenReturn(new PageImpl<>(List.of(), solicitud, 3L));

        PaginaResultadosLectura respuesta = servicio.consultarResultados(
                41L, null, 21_474_836, 100);
        assertPaginaExtrema(respuesta, 21_474_836, 3L, 1);
        verify(resultadoRepository).consultarPagina(41L, null, solicitud);
        verifyNoMoreInteractions(resultadoRepository);
    }

    @Test
    void debeResolverPrimerDesplazamientoNoRepresentable() {
        when(conciliacionRepository.existsById(41L)).thenReturn(true);
        when(resultadoRepository.contarPorTipo(41L)).thenReturn(List.<Object[]>of(
                new Object[]{"COINCIDENTE", 100L}, new Object[]{"INVALIDO_A", 1L}));
        assertPaginaExtrema(servicio.consultarResultados(41L, null, 21_474_837, 100),
                21_474_837, 101L, 2);
        verificarSoloConteo();
    }

    @Test
    void debeResolverPaginaMaximaSinFiltro() {
        when(conciliacionRepository.existsById(41L)).thenReturn(true);
        when(resultadoRepository.contarPorTipo(41L)).thenReturn(List.<Object[]>of(
                new Object[]{"SOLO_A", 1_000L}, new Object[]{"SOLO_B", 1_000L}));
        assertPaginaExtrema(servicio.consultarResultados(41L, null, Integer.MAX_VALUE, 100),
                Integer.MAX_VALUE, 2_000L, 20);
        verificarSoloConteo();
    }

    @Test
    void debeConservarConteoFiltradoEnPaginaExtrema() {
        when(conciliacionRepository.existsById(41L)).thenReturn(true);
        when(resultadoRepository.contarPorTipo(41L)).thenReturn(List.<Object[]>of(
                new Object[]{"COINCIDENTE", 200L}, new Object[]{"INVALIDO_A", 101L}));
        assertPaginaExtrema(servicio.consultarResultados(41L, TipoResultado.INVALIDO_A,
                Integer.MAX_VALUE, 100), Integer.MAX_VALUE, 101L, 2);
        verificarSoloConteo();
    }

    @Test
    void debeConservarCeroCuandoElFiltroNoTieneResultados() {
        when(conciliacionRepository.existsById(41L)).thenReturn(true);
        when(resultadoRepository.contarPorTipo(41L)).thenReturn(List.<Object[]>of(
                new Object[]{"COINCIDENTE", 3L}));
        assertPaginaExtrema(servicio.consultarResultados(41L, TipoResultado.INVALIDO_A,
                Integer.MAX_VALUE, 100), Integer.MAX_VALUE, 0L, 0);
        verificarSoloConteo();
    }

    @Test
    void debeMantenerConciliacionInexistenteEnPaginaExtrema() {
        when(conciliacionRepository.existsById(999L)).thenReturn(false);
        assertThrows(NoSuchElementException.class, () -> servicio.consultarResultados(
                999L, null, Integer.MAX_VALUE, 100));
        verifyNoInteractions(resultadoRepository);
    }

    @Test
    void debePropagarFalloDeConteoEnPaginaExtrema() {
        when(conciliacionRepository.existsById(41L)).thenReturn(true);
        var fallo = new org.springframework.dao.DataAccessResourceFailureException("fallo sintetico");
        when(resultadoRepository.contarPorTipo(41L)).thenThrow(fallo);
        assertSame(fallo, assertThrows(org.springframework.dao.DataAccessResourceFailureException.class,
                () -> servicio.consultarResultados(41L, null, Integer.MAX_VALUE, 100)));
        verificarSoloConteo();
    }

    @Test
    void debeRechazarConteoNegativoEnPaginaExtrema() {
        comprobarConteoInconsistente(List.<Object[]>of(new Object[]{"SOLO_A", -1L}));
    }

    @Test
    void debeRechazarTotalSuperiorAlLimiteContractual() {
        comprobarConteoInconsistente(List.<Object[]>of(
                new Object[]{"SOLO_A", 1_001L}, new Object[]{"SOLO_B", 1_000L}));
    }

    @Test
    void debeRechazarCategoriasDuplicadasEnConteo() {
        comprobarConteoInconsistente(List.<Object[]>of(
                new Object[]{"SOLO_A", 1L}, new Object[]{"SOLO_A", 2L}));
    }

    @Test
    void debeRechazarCategoriaDesconocidaEnConteo() {
        comprobarConteoInconsistente(List.<Object[]>of(new Object[]{"DESCONOCIDA", 1L}));
    }

    @Test
    void debeRechazarConteoNoEnteroLongEnProyeccion() {
        comprobarConteoInconsistente(List.<Object[]>of(new Object[]{"SOLO_A", 1.5}));
    }

    private void comprobarConteoInconsistente(List<Object[]> filas) {
        when(conciliacionRepository.existsById(41L)).thenReturn(true);
        when(resultadoRepository.contarPorTipo(41L)).thenReturn(filas);
        assertThrows(IllegalStateException.class, () -> servicio.consultarResultados(
                41L, null, Integer.MAX_VALUE, 100));
        verificarSoloConteo();
    }

    private void verificarSoloConteo() {
        verify(resultadoRepository).contarPorTipo(41L);
        verifyNoMoreInteractions(resultadoRepository);
    }

    private static void assertPaginaExtrema(PaginaResultadosLectura respuesta,
            int pagina, long total, int paginas) {
        assertTrue(respuesta.items().isEmpty());
        assertEquals(pagina, respuesta.pagina());
        assertEquals(100, respuesta.tamanio());
        assertEquals(total, respuesta.totalElementos());
        assertEquals(paginas, respuesta.totalPaginas());
    }
}
