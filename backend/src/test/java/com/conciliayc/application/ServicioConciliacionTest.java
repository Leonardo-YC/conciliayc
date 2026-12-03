package com.conciliayc.application;

import com.conciliayc.domain.csv.LectorEstructuralCsv;
import com.conciliayc.domain.model.TipoResultado;
import com.conciliayc.persistence.entity.ConciliacionEntity;
import com.conciliayc.persistence.entity.RegistroEntity;
import com.conciliayc.persistence.entity.ResultadoEntity;
import com.conciliayc.persistence.repository.ConciliacionJpaRepository;
import com.conciliayc.persistence.repository.RegistroJpaRepository;
import com.conciliayc.persistence.repository.ResultadoJpaRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ServicioConciliacionTest {

    @Mock
    private ConciliacionJpaRepository conciliacionRepository;

    @Mock
    private RegistroJpaRepository registroRepository;

    @Mock
    private ResultadoJpaRepository resultadoRepository;

    private ServicioConciliacion servicio;

    private static final String CABECERA =
            LectorEstructuralCsv.ENCABEZADO;

    private static String csv(String... filas) {
        return CABECERA + "\n" + String.join("\n", filas);
    }

    private static byte[] utf8(String contenido) {
        return contenido.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] archivoA() {
        return utf8(csv(
                "ENV-0100,2026-10-01,1,ENTREGADO",
                "ENV-0100,2026-10-02,1,ENTREGADO",
                "ENV-0101,2026-02-30,1,ENTREGADO",
                "ENV-0102,2026-10-01,0,PENDIENTE"
        ));
    }

    private static byte[] archivoB() {
        return utf8(csv(
                "ENV-0100,2026-10-01,1,ENTREGADO",
                "ENV-0102,2026-10-01,0,PENDIENTE"
        ));
    }

    @BeforeEach
    void prepararServicio() {
        servicio = new ServicioConciliacion(
                conciliacionRepository,
                registroRepository,
                resultadoRepository
        );
    }

    @Test
    void debeExponerVersionCanonicaSinAccederARepositorios() {

        String version = servicio.versionReglas();

        assertEquals(
                "C01-RN-1.0",
                version
        );

        assertEquals(
                MapeadorPersistencia.versionReglas(),
                version
        );

        verifyNoInteractions(
                conciliacionRepository,
                registroRepository,
                resultadoRepository
        );
    }

    private void simularIdentidadesOracle(
            AtomicReference<ConciliacionEntity> conciliacionCapturada,
            AtomicReference<List<RegistroEntity>> registrosCapturados,
            AtomicReference<List<ResultadoEntity>> resultadosCapturados
    ) {
        AtomicLong ids = new AtomicLong(100L);

        when(conciliacionRepository.saveAndFlush(
                any(ConciliacionEntity.class)
        )).thenAnswer(invocacion -> {
            ConciliacionEntity entidad = invocacion.getArgument(0);
            ReflectionTestUtils.setField(
                    entidad, "id", ids.incrementAndGet()
            );
            conciliacionCapturada.set(entidad);
            return entidad;
        });

        when(registroRepository.saveAllAndFlush(any()))
                .thenAnswer(invocacion -> {
                    List<RegistroEntity> entidades =
                            invocacion.getArgument(0);

                    for (RegistroEntity entidad : entidades) {
                        ReflectionTestUtils.setField(
                                entidad, "id", ids.incrementAndGet()
                        );
                    }

                    registrosCapturados.set(
                            List.copyOf(entidades)
                    );

                    return entidades;
                });

        when(resultadoRepository.saveAllAndFlush(any()))
                .thenAnswer(invocacion -> {
                    List<ResultadoEntity> entidades =
                            invocacion.getArgument(0);

                    for (ResultadoEntity entidad : entidades) {
                        ReflectionTestUtils.setField(
                                entidad, "id", ids.incrementAndGet()
                        );
                    }

                    resultadosCapturados.set(
                            List.copyOf(entidades)
                    );

                    return entidades;
                });
    }

    @Test
    void debePersistirModeloSinConfundirReferenciasDuplicadas()
            throws Exception {

        AtomicReference<ConciliacionEntity> conciliacion =
                new AtomicReference<>();

        AtomicReference<List<RegistroEntity>> registros =
                new AtomicReference<>();

        AtomicReference<List<ResultadoEntity>> resultados =
                new AtomicReference<>();

        simularIdentidadesOracle(
                conciliacion, registros, resultados
        );

        byte[] a = archivoA();
        byte[] b = archivoB();

        ResumenConciliacionPersistida resumen =
                servicio.ejecutar(
                        "archivo_a.csv", a,
                        "archivo_b.csv", b
                );

        assertTrue(resumen.id() > 0);
        assertEquals(4, resumen.filasA());
        assertEquals(2, resumen.filasB());
        assertEquals(5, resumen.totalResultados());

        assertEquals(
                2L,
                resumen.cantidadesPorTipo()
                        .get(TipoResultado.AMBIGUA_A)
        );

        assertEquals(
                1L,
                resumen.cantidadesPorTipo()
                        .get(TipoResultado.AMBIGUA_B)
        );

        assertEquals(
                1L,
                resumen.cantidadesPorTipo()
                        .get(TipoResultado.INVALIDO_A)
        );

        assertEquals(
                1L,
                resumen.cantidadesPorTipo()
                        .get(TipoResultado.COINCIDENTE)
        );

        assertEquals(6, registros.get().size());
        assertEquals(5, resultados.get().size());

        List<RegistroEntity> duplicados = registros.get()
                .stream()
                .filter(r -> "A".equals(r.getFuente()))
                .filter(r -> "ENV-0100".equals(
                        r.getReferenciaEnvio()
                ))
                .toList();

        assertEquals(2, duplicados.size());
        assertNotSame(duplicados.get(0), duplicados.get(1));
        assertNotEquals(
                duplicados.get(0).getId(),
                duplicados.get(1).getId()
        );

        assertNotEquals(
                duplicados.get(0).getNumeroLinea(),
                duplicados.get(1).getNumeroLinea()
        );

        List<ResultadoEntity> ambiguosA = resultados.get()
                .stream()
                .filter(r -> "AMBIGUA_A".equals(r.getTipo()))
                .toList();

        assertEquals(2, ambiguosA.size());

        assertTrue(
                ambiguosA.stream().anyMatch(
                        r -> r.getRegistroA() == duplicados.get(0)
                )
        );

        assertTrue(
                ambiguosA.stream().anyMatch(
                        r -> r.getRegistroA() == duplicados.get(1)
                )
        );

        assertEquals(
                2,
                ambiguosA.stream()
                        .map(r -> r.getRegistroA().getId())
                        .distinct()
                        .count()
        );

        RegistroEntity invalido = registros.get()
                .stream()
                .filter(r -> "N".equals(r.getValido()))
                .findFirst()
                .orElseThrow();

        assertEquals("FECHA_INVALIDA", invalido.getErrorCodigo());
        assertNull(invalido.getReferenciaEnvio());
        assertNull(invalido.getFechaRegistro());
        assertNull(invalido.getUnidades());
        assertNull(invalido.getEstado());

        assertEquals(
                conciliacion.get(),
                invalido.getConciliacion()
        );

        String esperadoA = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(a)
        );

        assertEquals(
                esperadoA,
                conciliacion.get().getHashA()
        );

        verify(conciliacionRepository).saveAndFlush(any());
        verify(registroRepository).saveAllAndFlush(any());
        verify(resultadoRepository).saveAllAndFlush(any());
    }

    @Test
    void debeRechazarArchivoGlobalmenteInvalidoSinEscribir() {

        byte[] invalido = utf8(
                "cabecera_incorrecta\nENV-0001,2026-10-01,1,ENTREGADO"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.ejecutar(
                        "a.csv", invalido,
                        "b.csv", archivoB()
                )
        );

        verifyNoInteractions(
                conciliacionRepository,
                registroRepository,
                resultadoRepository
        );
    }

    @Test
    void debePropagarExcepcionSiFallaPersistenciaDeResultados() {

        AtomicReference<ConciliacionEntity> conciliacion =
                new AtomicReference<>();

        AtomicReference<List<RegistroEntity>> registros =
                new AtomicReference<>();

        when(conciliacionRepository.saveAndFlush(any()))
                .thenAnswer(invocacion -> {
                    ConciliacionEntity entidad = invocacion.getArgument(0);
                    ReflectionTestUtils.setField(entidad, "id", 100L);
                    conciliacion.set(entidad);
                    return entidad;
                });

        when(registroRepository.saveAllAndFlush(any()))
                .thenAnswer(invocacion -> {
                    List<RegistroEntity> entidades =
                            invocacion.getArgument(0);

                    long id = 200L;

                    for (RegistroEntity entidad : entidades) {
                        ReflectionTestUtils.setField(
                                entidad, "id", id++
                        );
                    }

                    registros.set(List.copyOf(entidades));
                    return entidades;
                });

        when(resultadoRepository.saveAllAndFlush(any()))
                .thenThrow(new IllegalStateException(
                        "Fallo simulado de persistencia"
                ));

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> servicio.ejecutar(
                        "a.csv", archivoA(),
                        "b.csv", archivoB()
                )
        );

        assertEquals(
                "Fallo simulado de persistencia",
                error.getMessage()
        );

        assertNotNull(conciliacion.get());
        assertEquals(6, registros.get().size());

        verify(conciliacionRepository).saveAndFlush(any());
        verify(registroRepository).saveAllAndFlush(any());
        verify(resultadoRepository).saveAllAndFlush(any());
    }
}
