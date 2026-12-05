package com.conciliayc.domain.conciliacion;

import com.conciliayc.domain.model.CodigoErrorFila;
import com.conciliayc.domain.model.EstadoEntrega;
import com.conciliayc.domain.model.Fuente;
import com.conciliayc.domain.model.RegistroOperativo;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import com.conciliayc.domain.model.ResultadoConciliacion;
import com.conciliayc.domain.model.TipoResultado;

import static org.junit.jupiter.api.Assertions.*;

class MotorConciliacionTest {

    private static RegistroOperativo valido(
            Fuente fuente,
            int numeroLinea,
            String referencia
    ) {
        return RegistroOperativo.crearValido(
                fuente,
                numeroLinea,
                referencia + ",2026-10-01,1,ENTREGADO",
                referencia,
                LocalDate.of(2026, 10, 1),
                1,
                EstadoEntrega.ENTREGADO
        );
    }

    private static RegistroOperativo invalido(
            Fuente fuente,
            int numeroLinea,
            String textoOriginal
    ) {
        return RegistroOperativo.crearInvalido(
                fuente,
                numeroLinea,
                textoOriginal,
                CodigoErrorFila.FECHA_INVALIDA
        );
    }


    private static Map<String, List<RegistroOperativo>>
            agruparParaAmbiguedades(
                    Fuente fuente,
                    RegistroOperativo... registros
            ) {
        return MotorConciliacion.agruparValidosPorReferencia(
                Arrays.asList(registros),
                fuente
        );
    }



    private static RegistroOperativo validoConDatos(
        Fuente fuente,
        int numeroLinea,
        String referencia,
        LocalDate fecha,
        int unidades,
        EstadoEntrega estado
    ) {
        String textoOriginal = referencia
                + "," + fecha
                + "," + unidades
                + "," + estado.name();

        return RegistroOperativo.crearValido(
                fuente,
                numeroLinea,
                textoOriginal,
                referencia,
                fecha,
                unidades,
                estado
        );
    }

    private static long contarResultados(
        List<ResultadoConciliacion> resultados,
        TipoResultado tipo
    ) {
        return resultados.stream()
                .filter(resultado -> resultado.tipo() == tipo)
                .count();
    }

    @Test
    void debeAgruparUnaReferenciaValida() {
        RegistroOperativo registro =
                valido(Fuente.A, 2, "ENV-0001");

        Map<String, List<RegistroOperativo>> grupos =
                MotorConciliacion.agruparValidosPorReferencia(
                        List.of(registro),
                        Fuente.A
                );

        assertEquals(1, grupos.size());
        assertEquals(1, grupos.get("ENV-0001").size());

        assertSame(
                registro,
                grupos.get("ENV-0001").get(0)
        );
    }

    @Test
    void debeContarDuplicadosSinPerderRegistros() {
        RegistroOperativo primero =
                valido(Fuente.A, 2, "ENV-0001");

        RegistroOperativo segundo =
                valido(Fuente.A, 3, "ENV-0001");

        RegistroOperativo tercero =
                valido(Fuente.A, 4, "ENV-0002");

        RegistroOperativo cuarto =
                valido(Fuente.A, 5, "ENV-0001");

        Map<String, List<RegistroOperativo>> grupos =
                MotorConciliacion.agruparValidosPorReferencia(
                        List.of(
                                primero,
                                segundo,
                                tercero,
                                cuarto
                        ),
                        Fuente.A
                );

        assertEquals(2, grupos.size());
        assertEquals(3, grupos.get("ENV-0001").size());
        assertEquals(1, grupos.get("ENV-0002").size());

        assertEquals(
                List.of(primero, segundo, cuarto),
                grupos.get("ENV-0001")
        );

        assertEquals(
                List.of(tercero),
                grupos.get("ENV-0002")
        );
    }

    @Test
    void debeExcluirInvalidosAunqueMencionenLaMismaReferencia() {
        RegistroOperativo invalido1 = invalido(
                Fuente.A,
                2,
                "ENV-0001,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo registroValido =
                valido(Fuente.A, 3, "ENV-0001");

        RegistroOperativo invalido2 = invalido(
                Fuente.A,
                4,
                "ENV-9999,2026-02-30,1,ENTREGADO"
        );

        Map<String, List<RegistroOperativo>> grupos =
                MotorConciliacion.agruparValidosPorReferencia(
                        List.of(
                                invalido1,
                                registroValido,
                                invalido2
                        ),
                        Fuente.A
                );

        assertEquals(1, grupos.size());
        assertEquals(1, grupos.get("ENV-0001").size());

        assertSame(
                registroValido,
                grupos.get("ENV-0001").get(0)
        );

        assertFalse(grupos.containsKey("ENV-9999"));
    }

    @Test
    void debeMantenerFrecuenciasIndependientesPorFuente() {
        RegistroOperativo a1 =
                valido(Fuente.A, 2, "ENV-0001");

        RegistroOperativo a2 =
                valido(Fuente.A, 3, "ENV-0001");

        RegistroOperativo b1 =
                valido(Fuente.B, 2, "ENV-0001");

        Map<String, List<RegistroOperativo>> gruposA =
                MotorConciliacion.agruparValidosPorReferencia(
                        List.of(a1, a2),
                        Fuente.A
                );

        Map<String, List<RegistroOperativo>> gruposB =
                MotorConciliacion.agruparValidosPorReferencia(
                        List.of(b1),
                        Fuente.B
                );

        assertEquals(2, gruposA.get("ENV-0001").size());
        assertEquals(1, gruposB.get("ENV-0001").size());

        assertEquals(
                0,
                gruposA.getOrDefault("ENV-9999", List.of()).size()
        );

        assertSame(b1, gruposB.get("ENV-0001").get(0));
    }

    @Test
    void debeDevolverGruposVaciosCuandoNoHayValidos() {
        Map<String, List<RegistroOperativo>> vacio =
                MotorConciliacion.agruparValidosPorReferencia(
                        List.of(),
                        Fuente.A
                );

        assertTrue(vacio.isEmpty());

        RegistroOperativo invalido = invalido(
                Fuente.B,
                2,
                "ENV-0001,2026-02-30,1,ENTREGADO"
        );

        Map<String, List<RegistroOperativo>> soloInvalidos =
                MotorConciliacion.agruparValidosPorReferencia(
                        List.of(invalido),
                        Fuente.B
                );

        assertTrue(soloInvalidos.isEmpty());
    }

    @Test
    void debeRechazarNulosYFuentesIncorrectas() {
        RegistroOperativo validoA =
                valido(Fuente.A, 2, "ENV-0001");

        RegistroOperativo validoB =
                valido(Fuente.B, 2, "ENV-0001");

        RegistroOperativo invalidoB = invalido(
                Fuente.B,
                3,
                "ENV-0002,2026-02-30,1,ENTREGADO"
        );

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.agruparValidosPorReferencia(
                        null,
                        Fuente.A
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.agruparValidosPorReferencia(
                        List.of(validoA),
                        null
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.agruparValidosPorReferencia(
                        Arrays.asList(validoA, null),
                        Fuente.A
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> MotorConciliacion.agruparValidosPorReferencia(
                        List.of(validoB),
                        Fuente.A
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> MotorConciliacion.agruparValidosPorReferencia(
                        List.of(invalidoB),
                        Fuente.A
                )
        );
    }

    @Test
    void debeGarantizarOrdenEInmutabilidad() {
        RegistroOperativo r9 =
                valido(Fuente.A, 2, "ENV-0009");

        RegistroOperativo r1 =
                valido(Fuente.A, 3, "ENV-0001");

        RegistroOperativo r5 =
                valido(Fuente.A, 4, "ENV-0005");

        List<RegistroOperativo> entrada =
                new ArrayList<>(List.of(r9, r1, r5));

        Map<String, List<RegistroOperativo>> grupos =
                MotorConciliacion.agruparValidosPorReferencia(
                        entrada,
                        Fuente.A
                );

        assertEquals(
                List.of("ENV-0001", "ENV-0005", "ENV-0009"),
                new ArrayList<>(grupos.keySet())
        );

        assertEquals(
                List.of(r9, r1, r5),
                entrada
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> grupos.remove("ENV-0001")
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> grupos.get("ENV-0001").clear()
        );

        // Cambiar la lista original no cambia los grupos.
        entrada.clear();

        assertEquals(3, grupos.size());
        assertSame(r1, grupos.get("ENV-0001").get(0));
    }

    @Test
    void debeAgruparMilRegistrosSinPerdidas() {
        List<RegistroOperativo> entrada =
                new ArrayList<>();

        for (int i = 0; i < 1_000; i++) {
            String referencia =
                    "ENV-%04d".formatted((i % 10) + 1);

            entrada.add(
                    valido(Fuente.A, i + 2, referencia)
            );
        }

        Map<String, List<RegistroOperativo>> grupos =
                MotorConciliacion.agruparValidosPorReferencia(
                        entrada,
                        Fuente.A
                );

        assertEquals(10, grupos.size());

        int totalAgrupados = grupos.values()
                .stream()
                .mapToInt(List::size)
                .sum();

        assertEquals(1_000, totalAgrupados);

        for (int i = 1; i <= 10; i++) {
            String referencia =
                    "ENV-%04d".formatted(i);

            assertEquals(
                    100,
                    grupos.get(referencia).size()
            );
        }

        assertEquals(1_000, entrada.size());
        assertEquals(2, entrada.get(0).numeroLinea());
        assertEquals(1_001, entrada.get(999).numeroLinea());
    }


    @Test
    void debeClasificarInvalidoDeFuenteA() {
        RegistroOperativo registro = invalido(
                Fuente.A,
                2,
                "ENV-0001,2026-02-30,1,ENTREGADO"
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarInvalidos(
                        List.of(registro),
                        Fuente.A
                );

        assertEquals(1, resultados.size());

        ResultadoConciliacion resultado = resultados.get(0);

        assertEquals(TipoResultado.INVALIDO_A, resultado.tipo());
        assertSame(registro, resultado.registroA());
        assertNull(resultado.registroB());
        assertNull(resultado.camposDiferentes());
        assertNull(resultado.motivo());

        assertFalse(resultado.registroA().valido());
        assertEquals(
                CodigoErrorFila.FECHA_INVALIDA,
                resultado.registroA().codigoError()
        );
    }

    @Test
    void debeClasificarInvalidoDeFuenteB() {
        RegistroOperativo registro = invalido(
                Fuente.B,
                4,
                "ENV-0002,2026-02-30,1,ENTREGADO"
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarInvalidos(
                        List.of(registro),
                        Fuente.B
                );

        assertEquals(1, resultados.size());

        ResultadoConciliacion resultado = resultados.get(0);

        assertEquals(TipoResultado.INVALIDO_B, resultado.tipo());
        assertNull(resultado.registroA());
        assertSame(registro, resultado.registroB());
        assertNull(resultado.camposDiferentes());
        assertNull(resultado.motivo());

        assertFalse(resultado.registroB().valido());
        assertEquals(
                CodigoErrorFila.FECHA_INVALIDA,
                resultado.registroB().codigoError()
        );
    }

    @Test
    void debeOmitirRegistrosValidos() {
        RegistroOperativo valido1 =
                valido(Fuente.A, 2, "ENV-0001");

        RegistroOperativo valido2 =
                valido(Fuente.A, 3, "ENV-0002");

        RegistroOperativo invalido1 = invalido(
                Fuente.A,
                4,
                "ENV-0003,2026-02-30,1,ENTREGADO"
        );

        List<ResultadoConciliacion> soloValidos =
                MotorConciliacion.clasificarInvalidos(
                        List.of(valido1, valido2),
                        Fuente.A
                );

        assertTrue(soloValidos.isEmpty());

        List<ResultadoConciliacion> mixtos =
                MotorConciliacion.clasificarInvalidos(
                        List.of(
                                valido1,
                                invalido1,
                                valido2
                        ),
                        Fuente.A
                );

        assertEquals(1, mixtos.size());

        assertEquals(
                TipoResultado.INVALIDO_A,
                mixtos.get(0).tipo()
        );

        assertSame(
                invalido1,
                mixtos.get(0).registroA()
        );
    }

    @Test
    void debeConservarTodosLosInvalidosEnOrden() {
        RegistroOperativo invalido1 = invalido(
                Fuente.A,
                2,
                "ENV-0001,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo valido1 =
                valido(Fuente.A, 3, "ENV-0001");

        RegistroOperativo invalido2 = invalido(
                Fuente.A,
                4,
                "ENV-0002,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo valido2 =
                valido(Fuente.A, 5, "ENV-0003");

        RegistroOperativo invalido3 = invalido(
                Fuente.A,
                6,
                "ENV-0004,2026-02-30,1,ENTREGADO"
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarInvalidos(
                        List.of(
                                invalido1,
                                valido1,
                                invalido2,
                                valido2,
                                invalido3
                        ),
                        Fuente.A
                );

        assertEquals(3, resultados.size());

        assertSame(invalido1, resultados.get(0).registroA());
        assertSame(invalido2, resultados.get(1).registroA());
        assertSame(invalido3, resultados.get(2).registroA());

        assertEquals(2, resultados.get(0).registroA().numeroLinea());
        assertEquals(4, resultados.get(1).registroA().numeroLinea());
        assertEquals(6, resultados.get(2).registroA().numeroLinea());

        for (ResultadoConciliacion resultado : resultados) {
            assertEquals(TipoResultado.INVALIDO_A, resultado.tipo());
            assertNull(resultado.registroB());
        }
    }

    @Test
    void debeConservarCodigoErrorYNumeroLinea() {
        String textoOriginal =
                "ENV-0005,2026-10-01,ABC,ENTREGADO";

        RegistroOperativo registro =
                RegistroOperativo.crearInvalido(
                        Fuente.B,
                        27,
                        textoOriginal,
                        CodigoErrorFila.UNIDADES_INVALIDAS
                );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarInvalidos(
                        List.of(registro),
                        Fuente.B
                );

        assertEquals(1, resultados.size());

        ResultadoConciliacion resultado = resultados.get(0);

        assertEquals(TipoResultado.INVALIDO_B, resultado.tipo());
        assertNull(resultado.motivo());

        // Debe conservar el objeto original, no crear una copia.
        assertSame(registro, resultado.registroB());

        assertEquals(Fuente.B, resultado.registroB().fuente());
        assertEquals(27, resultado.registroB().numeroLinea());

        assertEquals(
                CodigoErrorFila.UNIDADES_INVALIDAS,
                resultado.registroB().codigoError()
        );

        assertEquals(
                textoOriginal,
                resultado.registroB().textoOriginal()
        );

        assertNull(resultado.registroB().referenciaEnvio());
        assertNull(resultado.registroB().fechaRegistro());
        assertNull(resultado.registroB().unidades());
        assertNull(resultado.registroB().estado());
    }

    @Test
    void debeClasificarLineaVaciaYLongitudExcedida() {
        RegistroOperativo lineaVacia =
                RegistroOperativo.crearInvalido(
                        Fuente.A,
                        2,
                        null,
                        CodigoErrorFila.NUMERO_COLUMNAS
                );

        RegistroOperativo longitudExcedida =
                RegistroOperativo.crearInvalido(
                        Fuente.A,
                        3,
                        null,
                        CodigoErrorFila.LONGITUD_LINEA
                );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarInvalidos(
                        List.of(lineaVacia, longitudExcedida),
                        Fuente.A
                );

        assertEquals(2, resultados.size());

        assertEquals(
                TipoResultado.INVALIDO_A,
                resultados.get(0).tipo()
        );

        assertEquals(
                TipoResultado.INVALIDO_A,
                resultados.get(1).tipo()
        );

        assertSame(
                lineaVacia,
                resultados.get(0).registroA()
        );

        assertSame(
                longitudExcedida,
                resultados.get(1).registroA()
        );

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                resultados.get(0).registroA().codigoError()
        );

        assertEquals(
                CodigoErrorFila.LONGITUD_LINEA,
                resultados.get(1).registroA().codigoError()
        );

        assertNull(resultados.get(0).registroA().textoOriginal());
        assertNull(resultados.get(1).registroA().textoOriginal());

        assertEquals(2, resultados.get(0).registroA().numeroLinea());
        assertEquals(3, resultados.get(1).registroA().numeroLinea());

        assertNull(resultados.get(0).registroB());
        assertNull(resultados.get(1).registroB());
    }

    @Test
    void debeRechazarNulosYFuentesIncorrectasEnClasificacionDeInvalidos() {
        RegistroOperativo validoA =
                valido(Fuente.A, 2, "ENV-0001");

        RegistroOperativo validoB =
                valido(Fuente.B, 2, "ENV-0001");

        RegistroOperativo invalidoB = invalido(
                Fuente.B,
                3,
                "ENV-0002,2026-02-30,1,ENTREGADO"
        );

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.clasificarInvalidos(
                        null,
                        Fuente.A
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.clasificarInvalidos(
                        List.of(validoA),
                        null
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.clasificarInvalidos(
                        Arrays.asList(validoA, null),
                        Fuente.A
                )
        );

        // Fuente incorrecta incluso para un registro valido.
        assertThrows(
                IllegalArgumentException.class,
                () -> MotorConciliacion.clasificarInvalidos(
                        List.of(validoB),
                        Fuente.A
                )
        );

        // Fuente incorrecta tambien para un registro invalido.
        assertThrows(
                IllegalArgumentException.class,
                () -> MotorConciliacion.clasificarInvalidos(
                        List.of(invalidoB),
                        Fuente.A
                )
        );

        // La validacion debe continuar despues de un valido.
        assertThrows(
                IllegalArgumentException.class,
                () -> MotorConciliacion.clasificarInvalidos(
                        List.of(validoA, invalidoB),
                        Fuente.A
                )
        );
    }

    @Test
    void debeDevolverListaInmutableYDeterminista() {
        RegistroOperativo invalido1 = invalido(
                Fuente.B,
                2,
                "ENV-0001,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo valido1 =
                valido(Fuente.B, 3, "ENV-0002");

        RegistroOperativo invalido2 = invalido(
                Fuente.B,
                4,
                "ENV-0003,2026-02-30,1,ENTREGADO"
        );

        List<RegistroOperativo> entrada =
                new ArrayList<>(
                        List.of(invalido1, valido1, invalido2)
                );

        List<RegistroOperativo> copiaOriginal =
                List.copyOf(entrada);

        List<ResultadoConciliacion> primera =
                MotorConciliacion.clasificarInvalidos(
                        entrada,
                        Fuente.B
                );

        List<ResultadoConciliacion> segunda =
                MotorConciliacion.clasificarInvalidos(
                        entrada,
                        Fuente.B
                );

        assertEquals(2, primera.size());
        assertEquals(primera, segunda);

        assertSame(invalido1, primera.get(0).registroB());
        assertSame(invalido2, primera.get(1).registroB());

        assertEquals(copiaOriginal, entrada);

        assertThrows(
                UnsupportedOperationException.class,
                () -> primera.clear()
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> primera.add(primera.get(0))
        );

        // La salida no depende de cambios posteriores
        // realizados sobre la lista original.
        entrada.clear();

        assertEquals(2, primera.size());

        assertSame(
                invalido1,
                primera.get(0).registroB()
        );

        assertSame(
                invalido2,
                primera.get(1).registroB()
        );
    }


    @Test
    void debeClasificarDuplicadosSoloEnFuenteA() {
        RegistroOperativo a1 =
                valido(Fuente.A, 2, "ENV-0001");

        RegistroOperativo a2 =
                valido(Fuente.A, 3, "ENV-0001");

        Map<String, List<RegistroOperativo>> gruposA =
                agruparParaAmbiguedades(
                        Fuente.A, a1, a2
                );

        Map<String, List<RegistroOperativo>> gruposB =
                agruparParaAmbiguedades(Fuente.B);

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAmbiguos(
                        gruposA, gruposB
                );

        assertEquals(2, resultados.size());

        assertEquals(
                TipoResultado.AMBIGUA_A,
                resultados.get(0).tipo()
        );
        assertEquals(
                TipoResultado.AMBIGUA_A,
                resultados.get(1).tipo()
        );

        assertSame(a1, resultados.get(0).registroA());
        assertSame(a2, resultados.get(1).registroA());

        for (ResultadoConciliacion resultado : resultados) {
            assertNull(resultado.registroB());
            assertNull(resultado.camposDiferentes());
            assertEquals(
                    "Referencia repetida en A (2)",
                    resultado.motivo()
            );
        }
    }

    @Test
    void debeClasificarDuplicadosSoloEnFuenteB() {
        RegistroOperativo b1 =
                valido(Fuente.B, 2, "ENV-0002");

        RegistroOperativo b2 =
                valido(Fuente.B, 3, "ENV-0002");

        Map<String, List<RegistroOperativo>> gruposA =
                agruparParaAmbiguedades(Fuente.A);

        Map<String, List<RegistroOperativo>> gruposB =
                agruparParaAmbiguedades(
                        Fuente.B, b1, b2
                );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAmbiguos(
                        gruposA, gruposB
                );

        assertEquals(2, resultados.size());

        assertEquals(
                TipoResultado.AMBIGUA_B,
                resultados.get(0).tipo()
        );
        assertEquals(
                TipoResultado.AMBIGUA_B,
                resultados.get(1).tipo()
        );

        assertSame(b1, resultados.get(0).registroB());
        assertSame(b2, resultados.get(1).registroB());

        for (ResultadoConciliacion resultado : resultados) {
            assertNull(resultado.registroA());
            assertNull(resultado.camposDiferentes());
            assertEquals(
                    "Referencia repetida en B (2)",
                    resultado.motivo()
            );
        }
    }

    @Test
    void debeBloquearReferenciaDuplicadaEnAConRegistroUnicoEnB() {
        RegistroOperativo a1 =
                valido(Fuente.A, 2, "ENV-0100");

        RegistroOperativo a2 =
                valido(Fuente.A, 3, "ENV-0100");

        RegistroOperativo b1 =
                valido(Fuente.B, 2, "ENV-0100");

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAmbiguos(
                        agruparParaAmbiguedades(
                                Fuente.A, a1, a2
                        ),
                        agruparParaAmbiguedades(
                                Fuente.B, b1
                        )
                );

        assertEquals(3, resultados.size());

        assertEquals(
                TipoResultado.AMBIGUA_A,
                resultados.get(0).tipo()
        );
        assertEquals(
                TipoResultado.AMBIGUA_A,
                resultados.get(1).tipo()
        );
        assertEquals(
                TipoResultado.AMBIGUA_B,
                resultados.get(2).tipo()
        );

        assertSame(a1, resultados.get(0).registroA());
        assertSame(a2, resultados.get(1).registroA());
        assertSame(b1, resultados.get(2).registroB());

        for (ResultadoConciliacion resultado : resultados) {
            assertEquals(
                    "Referencia repetida en A (2)",
                    resultado.motivo()
            );
            assertNull(resultado.camposDiferentes());
        }
    }

    @Test
    void debeBloquearReferenciaDuplicadaEnBConRegistroUnicoEnA() {
        RegistroOperativo a1 =
                valido(Fuente.A, 2, "ENV-0101");

        RegistroOperativo b1 =
                valido(Fuente.B, 2, "ENV-0101");

        RegistroOperativo b2 =
                valido(Fuente.B, 3, "ENV-0101");

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAmbiguos(
                        agruparParaAmbiguedades(
                                Fuente.A, a1
                        ),
                        agruparParaAmbiguedades(
                                Fuente.B, b1, b2
                        )
                );

        assertEquals(3, resultados.size());

        assertEquals(
                TipoResultado.AMBIGUA_A,
                resultados.get(0).tipo()
        );
        assertEquals(
                TipoResultado.AMBIGUA_B,
                resultados.get(1).tipo()
        );
        assertEquals(
                TipoResultado.AMBIGUA_B,
                resultados.get(2).tipo()
        );

        assertSame(a1, resultados.get(0).registroA());
        assertSame(b1, resultados.get(1).registroB());
        assertSame(b2, resultados.get(2).registroB());

        for (ResultadoConciliacion resultado : resultados) {
            assertEquals(
                    "Referencia repetida en B (2)",
                    resultado.motivo()
            );
        }
    }

    @Test
    void debeClasificarDuplicadosSimultaneosEnAmbasFuentes() {
        RegistroOperativo a1 =
                valido(Fuente.A, 2, "ENV-0200");

        RegistroOperativo a2 =
                valido(Fuente.A, 3, "ENV-0200");

        RegistroOperativo b1 =
                valido(Fuente.B, 2, "ENV-0200");

        RegistroOperativo b2 =
                valido(Fuente.B, 3, "ENV-0200");

        RegistroOperativo b3 =
                valido(Fuente.B, 4, "ENV-0200");

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAmbiguos(
                        agruparParaAmbiguedades(
                                Fuente.A, a1, a2
                        ),
                        agruparParaAmbiguedades(
                                Fuente.B, b1, b2, b3
                        )
                );

        assertEquals(5, resultados.size());

        assertSame(a1, resultados.get(0).registroA());
        assertSame(a2, resultados.get(1).registroA());
        assertSame(b1, resultados.get(2).registroB());
        assertSame(b2, resultados.get(3).registroB());
        assertSame(b3, resultados.get(4).registroB());

        for (int i = 0; i < resultados.size(); i++) {
            ResultadoConciliacion resultado = resultados.get(i);

            TipoResultado esperado = i < 2
                    ? TipoResultado.AMBIGUA_A
                    : TipoResultado.AMBIGUA_B;

            assertEquals(esperado, resultado.tipo());

            assertEquals(
                    "Referencia repetida en A (2) y B (3)",
                    resultado.motivo()
            );

            assertNull(resultado.camposDiferentes());

            assertTrue(
                    resultado.motivo().codePointCount(
                            0,
                            resultado.motivo().length()
                    ) <= 200
            );
        }
    }

    @Test
    void debeExcluirInvalidosDelConteoDeAmbiguedades() {
        RegistroOperativo invalidoA = invalido(
                Fuente.A,
                2,
                "ENV-0300,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo validoA =
                valido(Fuente.A, 3, "ENV-0300");

        RegistroOperativo invalidoB = invalido(
                Fuente.B,
                2,
                "ENV-0300,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo validoB =
                valido(Fuente.B, 3, "ENV-0300");

        Map<String, List<RegistroOperativo>> gruposA =
                agruparParaAmbiguedades(
                        Fuente.A, invalidoA, validoA
                );

        Map<String, List<RegistroOperativo>> gruposB =
                agruparParaAmbiguedades(
                        Fuente.B, invalidoB, validoB
                );

        assertEquals(1, gruposA.get("ENV-0300").size());
        assertEquals(1, gruposB.get("ENV-0300").size());

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAmbiguos(
                        gruposA, gruposB
                );

        // Los textos de las filas invalidas no incrementan
        // las frecuencias. La referencia sigue siendo 1:1.
        assertTrue(resultados.isEmpty());

        assertSame(
                validoA,
                gruposA.get("ENV-0300").get(0)
        );

        assertSame(
                validoB,
                gruposB.get("ENV-0300").get(0)
        );
    }

    @Test
    void debeOmitirReferenciasUnicasEnClasificacionDeAmbiguos() {
        RegistroOperativo a1 =
                valido(Fuente.A, 2, "ENV-0400");

        RegistroOperativo a2 =
                valido(Fuente.A, 3, "ENV-0401");

        RegistroOperativo b1 =
                valido(Fuente.B, 2, "ENV-0400");

        RegistroOperativo b2 =
                valido(Fuente.B, 3, "ENV-0402");

        Map<String, List<RegistroOperativo>> gruposA =
                agruparParaAmbiguedades(
                        Fuente.A, a1, a2
                );

        Map<String, List<RegistroOperativo>> gruposB =
                agruparParaAmbiguedades(
                        Fuente.B, b1, b2
                );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAmbiguos(
                        gruposA, gruposB
                );

        // ENV-0400 -> 1:1
        // ENV-0401 -> 1:0
        // ENV-0402 -> 0:1
        assertTrue(resultados.isEmpty());

        assertEquals(2, gruposA.size());
        assertEquals(2, gruposB.size());
    }

    @Test
    void debeOrdenarAmbiguosPorReferenciaFuenteYLinea() {
        RegistroOperativo a2Alta =
                valido(Fuente.A, 9, "ENV-0002");

        RegistroOperativo a1Alta =
                valido(Fuente.A, 8, "ENV-0001");

        RegistroOperativo a2Baja =
                valido(Fuente.A, 3, "ENV-0002");

        RegistroOperativo a1Baja =
                valido(Fuente.A, 5, "ENV-0001");

        RegistroOperativo b2 =
                valido(Fuente.B, 4, "ENV-0002");

        RegistroOperativo b1 =
                valido(Fuente.B, 7, "ENV-0001");

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAmbiguos(
                        agruparParaAmbiguedades(
                                Fuente.A,
                                a2Alta, a1Alta, a2Baja, a1Baja
                        ),
                        agruparParaAmbiguedades(
                                Fuente.B,
                                b2, b1
                        )
                );

        assertEquals(6, resultados.size());

        assertSame(a1Baja, resultados.get(0).registroA());
        assertSame(a1Alta, resultados.get(1).registroA());
        assertSame(b1, resultados.get(2).registroB());

        assertSame(a2Baja, resultados.get(3).registroA());
        assertSame(a2Alta, resultados.get(4).registroA());
        assertSame(b2, resultados.get(5).registroB());

        // La misma coleccion de registros, en otro orden,
        // debe producir la misma secuencia canonica.
        List<ResultadoConciliacion> reordenados =
                MotorConciliacion.clasificarAmbiguos(
                        agruparParaAmbiguedades(
                                Fuente.A,
                                a1Baja, a2Baja, a1Alta, a2Alta
                        ),
                        agruparParaAmbiguedades(
                                Fuente.B,
                                b1, b2
                        )
                );

        assertEquals(resultados, reordenados);
    }

    @Test
    void debeConservarRegistrosOriginalesYMotivosDeAmbiguedad() {
        RegistroOperativo aAlta =
                valido(Fuente.A, 10, "ENV-0700");

        RegistroOperativo aBaja =
                valido(Fuente.A, 2, "ENV-0700");

        RegistroOperativo bUnico =
                valido(Fuente.B, 6, "ENV-0700");

        Map<String, List<RegistroOperativo>> gruposA =
                agruparParaAmbiguedades(
                        Fuente.A, aAlta, aBaja
                );

        Map<String, List<RegistroOperativo>> gruposB =
                agruparParaAmbiguedades(
                        Fuente.B, bUnico
                );

        List<RegistroOperativo> ordenOriginalA =
                List.copyOf(gruposA.get("ENV-0700"));

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAmbiguos(
                        gruposA, gruposB
                );

        assertEquals(3, resultados.size());

        // El resultado se ordena por linea fisica.
        assertSame(aBaja, resultados.get(0).registroA());
        assertSame(aAlta, resultados.get(1).registroA());
        assertSame(bUnico, resultados.get(2).registroB());

        assertEquals(
                2,
                resultados.get(0).registroA().numeroLinea()
        );
        assertEquals(
                10,
                resultados.get(1).registroA().numeroLinea()
        );
        assertEquals(
                6,
                resultados.get(2).registroB().numeroLinea()
        );

        for (ResultadoConciliacion resultado : resultados) {
            assertEquals(
                    "Referencia repetida en A (2)",
                    resultado.motivo()
            );
            assertNull(resultado.camposDiferentes());
        }

        // Las listas internas originales no se reordenan.
        assertEquals(
                ordenOriginalA,
                gruposA.get("ENV-0700")
        );

        assertSame(aAlta, gruposA.get("ENV-0700").get(0));
        assertSame(aBaja, gruposA.get("ENV-0700").get(1));

        assertSame(
                bUnico,
                gruposB.get("ENV-0700").get(0)
        );
    }

    @Test
    void debeRechazarMapasNulosYDevolverListaInmutableDeAmbiguos() {
        Map<String, List<RegistroOperativo>> vacioA =
                agruparParaAmbiguedades(Fuente.A);

        Map<String, List<RegistroOperativo>> vacioB =
                agruparParaAmbiguedades(Fuente.B);

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.clasificarAmbiguos(
                        null, vacioB
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.clasificarAmbiguos(
                        vacioA, null
                )
        );

        List<ResultadoConciliacion> sinAmbiguos =
                MotorConciliacion.clasificarAmbiguos(
                        vacioA, vacioB
                );

        assertTrue(sinAmbiguos.isEmpty());

        assertThrows(
                UnsupportedOperationException.class,
                sinAmbiguos::clear
        );

        RegistroOperativo a1 =
                valido(Fuente.A, 2, "ENV-0800");

        RegistroOperativo a2 =
                valido(Fuente.A, 3, "ENV-0800");

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAmbiguos(
                        agruparParaAmbiguedades(
                                Fuente.A, a1, a2
                        ),
                        vacioB
                );

        assertEquals(2, resultados.size());

        assertThrows(
                UnsupportedOperationException.class,
                () -> resultados.add(resultados.get(0))
        );

        assertThrows(
                UnsupportedOperationException.class,
                resultados::clear
        );

        assertEquals(2, resultados.size());
    }


    @Test
    void debeClasificarParejaUnicaConCamposIguales() {
        RegistroOperativo a = validoConDatos(
                Fuente.A, 2, "ENV-0001",
                LocalDate.of(2026, 10, 1),
                2, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo b = validoConDatos(
                Fuente.B, 3, "ENV-0001",
                LocalDate.of(2026, 10, 1),
                2, EstadoEntrega.ENTREGADO
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarParejasUnicas(
                        agruparParaAmbiguedades(Fuente.A, a),
                        agruparParaAmbiguedades(Fuente.B, b)
                );

        assertEquals(1, resultados.size());

        ResultadoConciliacion resultado = resultados.get(0);

        assertEquals(TipoResultado.COINCIDENTE, resultado.tipo());
        assertSame(a, resultado.registroA());
        assertSame(b, resultado.registroB());
        assertNull(resultado.camposDiferentes());
        assertNull(resultado.motivo());

        assertTrue(resultado.registroA().valido());
        assertTrue(resultado.registroB().valido());
    }

    @Test
    void debeDetectarDiscrepanciaSoloEnFecha() {
        RegistroOperativo a = validoConDatos(
                Fuente.A, 2, "ENV-0002",
                LocalDate.of(2026, 10, 1),
                1, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo b = validoConDatos(
                Fuente.B, 2, "ENV-0002",
                LocalDate.of(2026, 10, 2),
                1, EstadoEntrega.ENTREGADO
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarParejasUnicas(
                        agruparParaAmbiguedades(Fuente.A, a),
                        agruparParaAmbiguedades(Fuente.B, b)
                );

        assertEquals(1, resultados.size());

        ResultadoConciliacion resultado = resultados.get(0);

        assertEquals(TipoResultado.DISCREPANTE, resultado.tipo());
        assertEquals("fecha_registro", resultado.camposDiferentes());
        assertNull(resultado.motivo());
        assertSame(a, resultado.registroA());
        assertSame(b, resultado.registroB());
    }

    @Test
    void debeDetectarDiscrepanciaSoloEnUnidades() {
        RegistroOperativo a = validoConDatos(
                Fuente.A, 2, "ENV-0003",
                LocalDate.of(2026, 10, 1),
                2, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo b = validoConDatos(
                Fuente.B, 2, "ENV-0003",
                LocalDate.of(2026, 10, 1),
                3, EstadoEntrega.ENTREGADO
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarParejasUnicas(
                        agruparParaAmbiguedades(Fuente.A, a),
                        agruparParaAmbiguedades(Fuente.B, b)
                );

        assertEquals(1, resultados.size());

        ResultadoConciliacion resultado = resultados.get(0);

        assertEquals(TipoResultado.DISCREPANTE, resultado.tipo());
        assertEquals("unidades", resultado.camposDiferentes());
        assertNull(resultado.motivo());
        assertSame(a, resultado.registroA());
        assertSame(b, resultado.registroB());
    }

    @Test
    void debeDetectarDiscrepanciaEnFechaYUnidades() {
        RegistroOperativo a = validoConDatos(
                Fuente.A, 2, "ENV-0004",
                LocalDate.of(2026, 10, 1),
                1, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo b = validoConDatos(
                Fuente.B, 2, "ENV-0004",
                LocalDate.of(2026, 10, 3),
                4, EstadoEntrega.ENTREGADO
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarParejasUnicas(
                        agruparParaAmbiguedades(Fuente.A, a),
                        agruparParaAmbiguedades(Fuente.B, b)
                );

        assertEquals(1, resultados.size());

        ResultadoConciliacion resultado = resultados.get(0);

        assertEquals(TipoResultado.DISCREPANTE, resultado.tipo());

        assertEquals(
                "fecha_registro,unidades",
                resultado.camposDiferentes()
        );

        assertNull(resultado.motivo());
    }

    @Test
    void debeDetectarDiscrepanciaEnUnidadesYEstado() {
        RegistroOperativo a = validoConDatos(
                Fuente.A, 2, "ENV-0005",
                LocalDate.of(2026, 10, 1),
                0, EstadoEntrega.PENDIENTE
        );

        RegistroOperativo b = validoConDatos(
                Fuente.B, 2, "ENV-0005",
                LocalDate.of(2026, 10, 1),
                2, EstadoEntrega.ENTREGADO
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarParejasUnicas(
                        agruparParaAmbiguedades(Fuente.A, a),
                        agruparParaAmbiguedades(Fuente.B, b)
                );

        assertEquals(1, resultados.size());

        ResultadoConciliacion resultado = resultados.get(0);

        assertEquals(TipoResultado.DISCREPANTE, resultado.tipo());

        assertEquals(
                "unidades,estado",
                resultado.camposDiferentes()
        );

        assertNull(resultado.motivo());

        // Ambos registros respetan RN-05.
        assertEquals(Integer.valueOf(0), a.unidades());
        assertEquals(EstadoEntrega.PENDIENTE, a.estado());

        assertEquals(Integer.valueOf(2), b.unidades());
        assertEquals(EstadoEntrega.ENTREGADO, b.estado());
    }

    @Test
    void debeDetectarDiscrepanciaEnLosTresCampos() {
        RegistroOperativo a = validoConDatos(
                Fuente.A, 2, "ENV-0006",
                LocalDate.of(2026, 10, 1),
                0, EstadoEntrega.PENDIENTE
        );

        RegistroOperativo b = validoConDatos(
                Fuente.B, 2, "ENV-0006",
                LocalDate.of(2026, 10, 4),
                3, EstadoEntrega.ENTREGADO
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarParejasUnicas(
                        agruparParaAmbiguedades(Fuente.A, a),
                        agruparParaAmbiguedades(Fuente.B, b)
                );

        assertEquals(1, resultados.size());

        ResultadoConciliacion resultado = resultados.get(0);

        assertEquals(TipoResultado.DISCREPANTE, resultado.tipo());

        assertEquals(
                "fecha_registro,unidades,estado",
                resultado.camposDiferentes()
        );

        assertNull(resultado.motivo());
        assertSame(a, resultado.registroA());
        assertSame(b, resultado.registroB());
    }

    @Test
    void debeExcluirReferenciasDuplicadasDeLasParejas() {
        // ENV-0300: duplicada en A, unica en B.
        RegistroOperativo a1 =
                valido(Fuente.A, 2, "ENV-0300");

        RegistroOperativo a2 =
                valido(Fuente.A, 3, "ENV-0300");

        RegistroOperativo b1 =
                valido(Fuente.B, 2, "ENV-0300");

        // ENV-0301: unica en A, duplicada en B.
        RegistroOperativo a3 =
                valido(Fuente.A, 4, "ENV-0301");

        RegistroOperativo b2 =
                valido(Fuente.B, 3, "ENV-0301");

        RegistroOperativo b3 =
                valido(Fuente.B, 4, "ENV-0301");

        // ENV-0302: unica en ambas fuentes.
        RegistroOperativo a4 =
                valido(Fuente.A, 5, "ENV-0302");

        RegistroOperativo b4 =
                valido(Fuente.B, 5, "ENV-0302");

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarParejasUnicas(
                        agruparParaAmbiguedades(
                                Fuente.A,
                                a1, a2, a3, a4
                        ),
                        agruparParaAmbiguedades(
                                Fuente.B,
                                b1, b2, b3, b4
                        )
                );

        // Solo ENV-0302 cumple la condicion 1:1.
        assertEquals(1, resultados.size());

        ResultadoConciliacion resultado = resultados.get(0);

        assertEquals(TipoResultado.COINCIDENTE, resultado.tipo());
        assertSame(a4, resultado.registroA());
        assertSame(b4, resultado.registroB());
        assertNull(resultado.camposDiferentes());
        assertNull(resultado.motivo());
    }

    @Test
    void debeOmitirReferenciasSinContraparte() {
        RegistroOperativo soloA =
                valido(Fuente.A, 2, "ENV-0400");

        RegistroOperativo soloB =
                valido(Fuente.B, 2, "ENV-0401");

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarParejasUnicas(
                        agruparParaAmbiguedades(
                                Fuente.A, soloA
                        ),
                        agruparParaAmbiguedades(
                                Fuente.B, soloB
                        )
                );

        // ENV-0400: 1:0.
        // ENV-0401: 0:1.
        // Las ausencias corresponden a E05.5.5.
        assertTrue(resultados.isEmpty());
    }

    @Test
    void debeExcluirInvalidosDelEmparejamiento() {
        RegistroOperativo invalidoA = invalido(
                Fuente.A,
                2,
                "ENV-0500,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo validoA =
                valido(Fuente.A, 3, "ENV-0500");

        RegistroOperativo invalidoB = invalido(
                Fuente.B,
                2,
                "ENV-0500,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo validoB =
                valido(Fuente.B, 3, "ENV-0500");

        RegistroOperativo sinPareja =
                valido(Fuente.A, 4, "ENV-0501");

        Map<String, List<RegistroOperativo>> gruposA =
                agruparParaAmbiguedades(
                        Fuente.A,
                        invalidoA, validoA, sinPareja
                );

        Map<String, List<RegistroOperativo>> gruposB =
                agruparParaAmbiguedades(
                        Fuente.B,
                        invalidoB, validoB
                );

        assertEquals(1, gruposA.get("ENV-0500").size());
        assertEquals(1, gruposB.get("ENV-0500").size());

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarParejasUnicas(
                        gruposA, gruposB
                );

        // Los invalidos no generan parejas ni duplicidad.
        assertEquals(1, resultados.size());

        ResultadoConciliacion resultado = resultados.get(0);

        assertEquals(TipoResultado.COINCIDENTE, resultado.tipo());
        assertSame(validoA, resultado.registroA());
        assertSame(validoB, resultado.registroB());
        assertNull(resultado.camposDiferentes());
    }

    @Test
    void debeOrdenarParejasPorReferenciaIndependientementeDeEntrada() {
        RegistroOperativo a3 =
                valido(Fuente.A, 2, "ENV-0603");

        RegistroOperativo a1 =
                valido(Fuente.A, 3, "ENV-0601");

        RegistroOperativo a2 =
                valido(Fuente.A, 4, "ENV-0602");

        RegistroOperativo b2 =
                valido(Fuente.B, 2, "ENV-0602");

        RegistroOperativo b3 =
                valido(Fuente.B, 3, "ENV-0603");

        RegistroOperativo b1 =
                valido(Fuente.B, 4, "ENV-0601");

        List<ResultadoConciliacion> primera =
                MotorConciliacion.clasificarParejasUnicas(
                        agruparParaAmbiguedades(
                                Fuente.A, a3, a1, a2
                        ),
                        agruparParaAmbiguedades(
                                Fuente.B, b2, b3, b1
                        )
                );

        assertEquals(3, primera.size());

        assertSame(a1, primera.get(0).registroA());
        assertSame(b1, primera.get(0).registroB());

        assertSame(a2, primera.get(1).registroA());
        assertSame(b2, primera.get(1).registroB());

        assertSame(a3, primera.get(2).registroA());
        assertSame(b3, primera.get(2).registroB());

        List<ResultadoConciliacion> segunda =
                MotorConciliacion.clasificarParejasUnicas(
                        agruparParaAmbiguedades(
                                Fuente.A, a2, a3, a1
                        ),
                        agruparParaAmbiguedades(
                                Fuente.B, b1, b2, b3
                        )
                );

        assertEquals(primera, segunda);

        for (ResultadoConciliacion resultado : primera) {
            assertEquals(TipoResultado.COINCIDENTE, resultado.tipo());
            assertNull(resultado.camposDiferentes());
            assertNull(resultado.motivo());
        }
    }

    @Test
    void debeConservarIdentidadReferenciasYMotivosDeParejas() {
        RegistroOperativo a = validoConDatos(
                Fuente.A, 2, "ENV-0700",
                LocalDate.of(2026, 10, 1),
                2, EstadoEntrega.ENTREGADO
        );

        // El texto original difiere, pero los cuatro
        // valores normalizados son iguales.
        RegistroOperativo b =
                RegistroOperativo.crearValido(
                        Fuente.B,
                        9,
                        " env-0700 , 2026-10-01 , 2 , entregado ",
                        "ENV-0700",
                        LocalDate.of(2026, 10, 1),
                        2,
                        EstadoEntrega.ENTREGADO
                );

        Map<String, List<RegistroOperativo>> gruposA =
                agruparParaAmbiguedades(Fuente.A, a);

        Map<String, List<RegistroOperativo>> gruposB =
                agruparParaAmbiguedades(Fuente.B, b);

        List<RegistroOperativo> originalesA =
                List.copyOf(gruposA.get("ENV-0700"));

        List<RegistroOperativo> originalesB =
                List.copyOf(gruposB.get("ENV-0700"));

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarParejasUnicas(
                        gruposA, gruposB
                );

        assertEquals(1, resultados.size());

        ResultadoConciliacion resultado = resultados.get(0);

        assertEquals(TipoResultado.COINCIDENTE, resultado.tipo());
        assertSame(a, resultado.registroA());
        assertSame(b, resultado.registroB());

        assertEquals(
                resultado.registroA().referenciaEnvio(),
                resultado.registroB().referenciaEnvio()
        );

        assertNotEquals(a.textoOriginal(), b.textoOriginal());
        assertNotEquals(a.numeroLinea(), b.numeroLinea());

        assertNull(resultado.camposDiferentes());
        assertNull(resultado.motivo());

        // El metodo no altera las agrupaciones originales.
        assertEquals(originalesA, gruposA.get("ENV-0700"));
        assertEquals(originalesB, gruposB.get("ENV-0700"));
    }

    @Test
    void debeRechazarMapasNulosYDevolverParejasInmutables() {
        Map<String, List<RegistroOperativo>> vacioA =
                agruparParaAmbiguedades(Fuente.A);

        Map<String, List<RegistroOperativo>> vacioB =
                agruparParaAmbiguedades(Fuente.B);

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.clasificarParejasUnicas(
                        null, vacioB
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.clasificarParejasUnicas(
                        vacioA, null
                )
        );

        List<ResultadoConciliacion> sinParejas =
                MotorConciliacion.clasificarParejasUnicas(
                        vacioA, vacioB
                );

        assertTrue(sinParejas.isEmpty());

        assertThrows(
                UnsupportedOperationException.class,
                sinParejas::clear
        );

        RegistroOperativo a =
                valido(Fuente.A, 2, "ENV-0800");

        RegistroOperativo b =
                valido(Fuente.B, 2, "ENV-0800");

        Map<String, List<RegistroOperativo>> gruposA =
                agruparParaAmbiguedades(Fuente.A, a);

        Map<String, List<RegistroOperativo>> gruposB =
                agruparParaAmbiguedades(Fuente.B, b);

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarParejasUnicas(
                        gruposA, gruposB
                );

        assertEquals(1, resultados.size());

        assertThrows(
                UnsupportedOperationException.class,
                () -> resultados.add(resultados.get(0))
        );

        assertThrows(
                UnsupportedOperationException.class,
                resultados::clear
        );

        assertEquals(1, resultados.size());
        assertSame(a, resultados.get(0).registroA());
        assertSame(b, resultados.get(0).registroB());

        assertEquals(1, gruposA.get("ENV-0800").size());
        assertEquals(1, gruposB.get("ENV-0800").size());
    }


    @Test
    void debeClasificarReferenciaUnicaSoloEnFuenteA() {
        RegistroOperativo a =
                valido(Fuente.A, 2, "ENV-0100");

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAusentes(
                        agruparParaAmbiguedades(Fuente.A, a),
                        agruparParaAmbiguedades(Fuente.B)
                );

        assertEquals(1, resultados.size());

        ResultadoConciliacion resultado = resultados.get(0);

        assertEquals(TipoResultado.SOLO_A, resultado.tipo());
        assertSame(a, resultado.registroA());
        assertNull(resultado.registroB());
        assertNull(resultado.camposDiferentes());
        assertNull(resultado.motivo());

        assertTrue(resultado.registroA().valido());
        assertEquals(Fuente.A, resultado.registroA().fuente());
        assertEquals("ENV-0100", resultado.registroA().referenciaEnvio());
    }

    @Test
    void debeClasificarReferenciaUnicaSoloEnFuenteB() {
        RegistroOperativo b =
                valido(Fuente.B, 5, "ENV-0101");

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAusentes(
                        agruparParaAmbiguedades(Fuente.A),
                        agruparParaAmbiguedades(Fuente.B, b)
                );

        assertEquals(1, resultados.size());

        ResultadoConciliacion resultado = resultados.get(0);

        assertEquals(TipoResultado.SOLO_B, resultado.tipo());
        assertNull(resultado.registroA());
        assertSame(b, resultado.registroB());
        assertNull(resultado.camposDiferentes());
        assertNull(resultado.motivo());

        assertTrue(resultado.registroB().valido());
        assertEquals(Fuente.B, resultado.registroB().fuente());
        assertEquals("ENV-0101", resultado.registroB().referenciaEnvio());
    }

    @Test
    void debeClasificarReferenciasDistintasDeAmbasFuentesComoAusentes() {
        RegistroOperativo a =
                valido(Fuente.A, 2, "ENV-0203");

        RegistroOperativo b =
                valido(Fuente.B, 3, "ENV-0201");

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAusentes(
                        agruparParaAmbiguedades(Fuente.A, a),
                        agruparParaAmbiguedades(Fuente.B, b)
                );

        assertEquals(2, resultados.size());

        // ENV-0201 debe aparecer antes de ENV-0203.
        ResultadoConciliacion primero = resultados.get(0);
        ResultadoConciliacion segundo = resultados.get(1);

        assertEquals(TipoResultado.SOLO_B, primero.tipo());
        assertNull(primero.registroA());
        assertSame(b, primero.registroB());
        assertNull(primero.camposDiferentes());
        assertNull(primero.motivo());

        assertEquals(TipoResultado.SOLO_A, segundo.tipo());
        assertSame(a, segundo.registroA());
        assertNull(segundo.registroB());
        assertNull(segundo.camposDiferentes());
        assertNull(segundo.motivo());
    }

    @Test
    void debeOmitirReferenciasEmparejadasEnClasificacionDeAusentes() {
        RegistroOperativo a1 =
                valido(Fuente.A, 2, "ENV-0400");

        RegistroOperativo a2 =
                valido(Fuente.A, 3, "ENV-0401");

        RegistroOperativo b1 =
                valido(Fuente.B, 2, "ENV-0400");

        RegistroOperativo b2 =
                valido(Fuente.B, 3, "ENV-0401");

        Map<String, List<RegistroOperativo>> gruposA =
                agruparParaAmbiguedades(
                        Fuente.A, a1, a2
                );

        Map<String, List<RegistroOperativo>> gruposB =
                agruparParaAmbiguedades(
                        Fuente.B, b1, b2
                );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAusentes(
                        gruposA, gruposB
                );

        // Ambas referencias son 1:1.
        // Corresponden a E05.5.4, no a SOLO_A/B.
        assertTrue(resultados.isEmpty());

        assertEquals(1, gruposA.get("ENV-0400").size());
        assertEquals(1, gruposB.get("ENV-0400").size());
        assertEquals(1, gruposA.get("ENV-0401").size());
        assertEquals(1, gruposB.get("ENV-0401").size());
    }

    @Test
    void debeExcluirDuplicadosSinContraparteDeLasAusencias() {
        // ENV-0500: 2 registros en A y ninguno en B.
        RegistroOperativo a1 =
                valido(Fuente.A, 2, "ENV-0500");

        RegistroOperativo a2 =
                valido(Fuente.A, 3, "ENV-0500");

        // ENV-0501: ninguno en A y 2 en B.
        RegistroOperativo b1 =
                valido(Fuente.B, 2, "ENV-0501");

        RegistroOperativo b2 =
                valido(Fuente.B, 3, "ENV-0501");

        Map<String, List<RegistroOperativo>> gruposA =
                agruparParaAmbiguedades(
                        Fuente.A, a1, a2
                );

        Map<String, List<RegistroOperativo>> gruposB =
                agruparParaAmbiguedades(
                        Fuente.B, b1, b2
                );

        assertEquals(2, gruposA.get("ENV-0500").size());
        assertEquals(2, gruposB.get("ENV-0501").size());

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAusentes(
                        gruposA, gruposB
                );

        // 2:0 y 0:2 son ambiguos, no ausencias.
        assertTrue(resultados.isEmpty());
    }

    @Test
    void debeExcluirReferenciasAmbiguasConContraparteUnica() {
        // ENV-0601: 2 en A, 1 en B.
        RegistroOperativo a1 =
                valido(Fuente.A, 2, "ENV-0601");

        RegistroOperativo a2 =
                valido(Fuente.A, 3, "ENV-0601");

        RegistroOperativo b1 =
                valido(Fuente.B, 2, "ENV-0601");

        // ENV-0602: 1 en A, 2 en B.
        RegistroOperativo a3 =
                valido(Fuente.A, 4, "ENV-0602");

        RegistroOperativo b2 =
                valido(Fuente.B, 3, "ENV-0602");

        RegistroOperativo b3 =
                valido(Fuente.B, 4, "ENV-0602");

        Map<String, List<RegistroOperativo>> gruposA =
                agruparParaAmbiguedades(
                        Fuente.A, a1, a2, a3
                );

        Map<String, List<RegistroOperativo>> gruposB =
                agruparParaAmbiguedades(
                        Fuente.B, b1, b2, b3
                );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAusentes(
                        gruposA, gruposB
                );

        // Una referencia duplicada bloquea toda la clave.
        assertTrue(resultados.isEmpty());

        assertEquals(2, gruposA.get("ENV-0601").size());
        assertEquals(1, gruposB.get("ENV-0601").size());
        assertEquals(1, gruposA.get("ENV-0602").size());
        assertEquals(2, gruposB.get("ENV-0602").size());
    }

    @Test
    void debeExcluirInvalidosYClasificarAusenciaValida() {
        // El texto del invalido A menciona ENV-0701,
        // pero no constituye una contraparte valida.
        RegistroOperativo invalidoA = invalido(
                Fuente.A,
                2,
                "ENV-0701,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo validoB =
                valido(Fuente.B, 3, "ENV-0701");

        // Situacion inversa: el invalido B menciona
        // la referencia del unico registro valido A.
        RegistroOperativo validoA =
                valido(Fuente.A, 4, "ENV-0702");

        RegistroOperativo invalidoB = invalido(
                Fuente.B,
                2,
                "ENV-0702,2026-02-30,1,ENTREGADO"
        );

        Map<String, List<RegistroOperativo>> gruposA =
                agruparParaAmbiguedades(
                        Fuente.A, invalidoA, validoA
                );

        Map<String, List<RegistroOperativo>> gruposB =
                agruparParaAmbiguedades(
                        Fuente.B, validoB, invalidoB
                );

        assertFalse(gruposA.containsKey("ENV-0701"));
        assertFalse(gruposB.containsKey("ENV-0702"));

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAusentes(
                        gruposA, gruposB
                );

        assertEquals(2, resultados.size());

        // ENV-0701 -> SOLO_B.
        assertEquals(
                TipoResultado.SOLO_B,
                resultados.get(0).tipo()
        );
        assertSame(
                validoB,
                resultados.get(0).registroB()
        );
        assertNull(resultados.get(0).registroA());

        // ENV-0702 -> SOLO_A.
        assertEquals(
                TipoResultado.SOLO_A,
                resultados.get(1).tipo()
        );
        assertSame(
                validoA,
                resultados.get(1).registroA()
        );
        assertNull(resultados.get(1).registroB());

        for (ResultadoConciliacion resultado : resultados) {
            assertNull(resultado.camposDiferentes());
            assertNull(resultado.motivo());
        }

        assertFalse(invalidoA.valido());
        assertFalse(invalidoB.valido());
    }

    @Test
    void debeDevolverListaVaciaSinReferenciasValidas() {
        Map<String, List<RegistroOperativo>> vacioA =
                agruparParaAmbiguedades(Fuente.A);

        Map<String, List<RegistroOperativo>> vacioB =
                agruparParaAmbiguedades(Fuente.B);

        List<ResultadoConciliacion> sinRegistros =
                MotorConciliacion.clasificarAusentes(
                        vacioA, vacioB
                );

        assertTrue(sinRegistros.isEmpty());

        RegistroOperativo invalidoA = invalido(
                Fuente.A,
                2,
                "ENV-0800,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo invalidoB = invalido(
                Fuente.B,
                2,
                "ENV-0801,2026-02-30,1,ENTREGADO"
        );

        Map<String, List<RegistroOperativo>> soloInvalidosA =
                agruparParaAmbiguedades(
                        Fuente.A, invalidoA
                );

        Map<String, List<RegistroOperativo>> soloInvalidosB =
                agruparParaAmbiguedades(
                        Fuente.B, invalidoB
                );

        assertTrue(soloInvalidosA.isEmpty());
        assertTrue(soloInvalidosB.isEmpty());

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAusentes(
                        soloInvalidosA,
                        soloInvalidosB
                );

        assertTrue(resultados.isEmpty());
    }

    @Test
    void debeOrdenarAusenciasPorReferenciaIndependientementeDeEntrada() {
        RegistroOperativo a9 =
                valido(Fuente.A, 2, "ENV-0909");

        RegistroOperativo a2 =
                valido(Fuente.A, 3, "ENV-0902");

        RegistroOperativo b5 =
                valido(Fuente.B, 2, "ENV-0905");

        RegistroOperativo b1 =
                valido(Fuente.B, 3, "ENV-0901");

        List<ResultadoConciliacion> primera =
                MotorConciliacion.clasificarAusentes(
                        agruparParaAmbiguedades(
                                Fuente.A, a9, a2
                        ),
                        agruparParaAmbiguedades(
                                Fuente.B, b5, b1
                        )
                );

        assertEquals(4, primera.size());

        // ENV-0901, ENV-0902, ENV-0905, ENV-0909.
        assertEquals(TipoResultado.SOLO_B, primera.get(0).tipo());
        assertSame(b1, primera.get(0).registroB());

        assertEquals(TipoResultado.SOLO_A, primera.get(1).tipo());
        assertSame(a2, primera.get(1).registroA());

        assertEquals(TipoResultado.SOLO_B, primera.get(2).tipo());
        assertSame(b5, primera.get(2).registroB());

        assertEquals(TipoResultado.SOLO_A, primera.get(3).tipo());
        assertSame(a9, primera.get(3).registroA());

        List<ResultadoConciliacion> segunda =
                MotorConciliacion.clasificarAusentes(
                        agruparParaAmbiguedades(
                                Fuente.A, a2, a9
                        ),
                        agruparParaAmbiguedades(
                                Fuente.B, b1, b5
                        )
                );

        assertEquals(primera, segunda);
    }

    @Test
    void debeConservarRegistrosOriginalesYComponentesDeSolo() {
        RegistroOperativo a = validoConDatos(
                Fuente.A,
                17,
                "ENV-1000",
                LocalDate.of(2026, 10, 7),
                0,
                EstadoEntrega.PENDIENTE
        );

        RegistroOperativo b = validoConDatos(
                Fuente.B,
                29,
                "ENV-1001",
                LocalDate.of(2026, 10, 8),
                3,
                EstadoEntrega.ENTREGADO
        );

        Map<String, List<RegistroOperativo>> gruposA =
                agruparParaAmbiguedades(Fuente.A, a);

        Map<String, List<RegistroOperativo>> gruposB =
                agruparParaAmbiguedades(Fuente.B, b);

        List<RegistroOperativo> originalesA =
                List.copyOf(gruposA.get("ENV-1000"));

        List<RegistroOperativo> originalesB =
                List.copyOf(gruposB.get("ENV-1001"));

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAusentes(
                        gruposA, gruposB
                );

        assertEquals(2, resultados.size());

        ResultadoConciliacion soloA = resultados.get(0);
        ResultadoConciliacion soloB = resultados.get(1);

        assertEquals(TipoResultado.SOLO_A, soloA.tipo());
        assertSame(a, soloA.registroA());
        assertNull(soloA.registroB());
        assertNull(soloA.camposDiferentes());
        assertNull(soloA.motivo());

        assertEquals(Fuente.A, soloA.registroA().fuente());
        assertEquals(17, soloA.registroA().numeroLinea());
        assertEquals("ENV-1000", soloA.registroA().referenciaEnvio());
        assertEquals(LocalDate.of(2026, 10, 7),
                soloA.registroA().fechaRegistro());
        assertEquals(Integer.valueOf(0),
                soloA.registroA().unidades());
        assertEquals(EstadoEntrega.PENDIENTE,
                soloA.registroA().estado());

        assertEquals(TipoResultado.SOLO_B, soloB.tipo());
        assertNull(soloB.registroA());
        assertSame(b, soloB.registroB());
        assertNull(soloB.camposDiferentes());
        assertNull(soloB.motivo());

        assertEquals(Fuente.B, soloB.registroB().fuente());
        assertEquals(29, soloB.registroB().numeroLinea());
        assertEquals("ENV-1001", soloB.registroB().referenciaEnvio());
        assertEquals(LocalDate.of(2026, 10, 8),
                soloB.registroB().fechaRegistro());
        assertEquals(Integer.valueOf(3),
                soloB.registroB().unidades());
        assertEquals(EstadoEntrega.ENTREGADO,
                soloB.registroB().estado());

        // No se han sustituido ni modificado los registros.
        assertEquals(originalesA, gruposA.get("ENV-1000"));
        assertEquals(originalesB, gruposB.get("ENV-1001"));
        assertSame(a, gruposA.get("ENV-1000").get(0));
        assertSame(b, gruposB.get("ENV-1001").get(0));
    }

    @Test
    void debeRechazarMapasNulosYDevolverAusenciasInmutables() {
        Map<String, List<RegistroOperativo>> vacioA =
                agruparParaAmbiguedades(Fuente.A);

        Map<String, List<RegistroOperativo>> vacioB =
                agruparParaAmbiguedades(Fuente.B);

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.clasificarAusentes(
                        null, vacioB
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.clasificarAusentes(
                        vacioA, null
                )
        );

        List<ResultadoConciliacion> vacia =
                MotorConciliacion.clasificarAusentes(
                        vacioA, vacioB
                );

        assertTrue(vacia.isEmpty());

        assertThrows(
                UnsupportedOperationException.class,
                vacia::clear
        );

        RegistroOperativo a =
                valido(Fuente.A, 2, "ENV-1100");

        RegistroOperativo b =
                valido(Fuente.B, 4, "ENV-1101");

        Map<String, List<RegistroOperativo>> gruposA =
                agruparParaAmbiguedades(Fuente.A, a);

        Map<String, List<RegistroOperativo>> gruposB =
                agruparParaAmbiguedades(Fuente.B, b);

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.clasificarAusentes(
                        gruposA, gruposB
                );

        assertEquals(2, resultados.size());

        assertThrows(
                UnsupportedOperationException.class,
                () -> resultados.add(resultados.get(0))
        );

        assertThrows(
                UnsupportedOperationException.class,
                resultados::clear
        );

        assertEquals(2, resultados.size());

        assertSame(a, resultados.get(0).registroA());
        assertSame(b, resultados.get(1).registroB());

        assertEquals(1, gruposA.get("ENV-1100").size());
        assertEquals(1, gruposB.get("ENV-1101").size());
    }


    @Test
    void debeIntegrarLasOchoCategoriasYConservarParticipacion() {
        RegistroOperativo aCoin =
                valido(Fuente.A, 2, "ENV-0001");

        RegistroOperativo aDisc = validoConDatos(
                Fuente.A, 3, "ENV-0002",
                LocalDate.of(2026, 10, 1),
                2, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo aSolo =
                valido(Fuente.A, 4, "ENV-0003");

        RegistroOperativo aAmb1 =
                valido(Fuente.A, 5, "ENV-0005");

        RegistroOperativo aAmb2 =
                valido(Fuente.A, 6, "ENV-0005");

        RegistroOperativo aInv = invalido(
                Fuente.A, 7,
                "ENV-0009,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo bCoin =
                valido(Fuente.B, 2, "ENV-0001");

        RegistroOperativo bDisc = validoConDatos(
                Fuente.B, 3, "ENV-0002",
                LocalDate.of(2026, 10, 1),
                3, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo bSolo =
                valido(Fuente.B, 4, "ENV-0004");

        RegistroOperativo bAmb =
                valido(Fuente.B, 5, "ENV-0005");

        RegistroOperativo bInv = invalido(
                Fuente.B, 6,
                "ENV-0008,2026-02-30,1,ENTREGADO"
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.conciliar(
                        List.of(
                                aCoin, aDisc, aSolo,
                                aAmb1, aAmb2, aInv
                        ),
                        List.of(
                                bCoin, bDisc, bSolo,
                                bAmb, bInv
                        )
                );

        assertEquals(9, resultados.size());

        assertEquals(1, contarResultados(
                resultados, TipoResultado.COINCIDENTE
        ));
        assertEquals(1, contarResultados(
                resultados, TipoResultado.DISCREPANTE
        ));
        assertEquals(1, contarResultados(
                resultados, TipoResultado.SOLO_A
        ));
        assertEquals(1, contarResultados(
                resultados, TipoResultado.SOLO_B
        ));
        assertEquals(2, contarResultados(
                resultados, TipoResultado.AMBIGUA_A
        ));
        assertEquals(1, contarResultados(
                resultados, TipoResultado.AMBIGUA_B
        ));
        assertEquals(1, contarResultados(
                resultados, TipoResultado.INVALIDO_A
        ));
        assertEquals(1, contarResultados(
                resultados, TipoResultado.INVALIDO_B
        ));

        // Orden canonico global.
        assertSame(aCoin, resultados.get(0).registroA());
        assertSame(bCoin, resultados.get(0).registroB());

        assertSame(aDisc, resultados.get(1).registroA());
        assertSame(bDisc, resultados.get(1).registroB());
        assertEquals(
                "unidades",
                resultados.get(1).camposDiferentes()
        );

        assertSame(aSolo, resultados.get(2).registroA());
        assertSame(bSolo, resultados.get(3).registroB());

        assertSame(aAmb1, resultados.get(4).registroA());
        assertSame(aAmb2, resultados.get(5).registroA());
        assertSame(bAmb, resultados.get(6).registroB());

        // Las referencias nulas quedan al final.
        assertSame(aInv, resultados.get(7).registroA());
        assertSame(bInv, resultados.get(8).registroB());

        // FA = 6, FB = 5, P = 2, U = 7.
        assertEquals(11, 2 * 2 + 7);
    }

    @Test
    void debeConciliarAmbosArchivosVacios() {
        List<ResultadoConciliacion> resultados =
                MotorConciliacion.conciliar(
                        List.of(),
                        List.of()
                );

        assertTrue(resultados.isEmpty());

        assertThrows(
                UnsupportedOperationException.class,
                resultados::clear
        );

        assertEquals(
                resultados,
                MotorConciliacion.conciliar(
                        List.of(),
                        List.of()
                )
        );
    }

    @Test
    void debeIntegrarSoloValidosConParejasYAusencias() {
        RegistroOperativo aCoin =
                valido(Fuente.A, 2, "ENV-0010");

        RegistroOperativo bCoin =
                valido(Fuente.B, 2, "ENV-0010");

        RegistroOperativo aDisc =
                valido(Fuente.A, 3, "ENV-0011");

        RegistroOperativo bDisc = validoConDatos(
                Fuente.B, 3, "ENV-0011",
                LocalDate.of(2026, 10, 2),
                1, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo aSolo =
                valido(Fuente.A, 4, "ENV-0012");

        RegistroOperativo bSolo =
                valido(Fuente.B, 4, "ENV-0013");

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.conciliar(
                        List.of(aSolo, aDisc, aCoin),
                        List.of(bSolo, bCoin, bDisc)
                );

        assertEquals(4, resultados.size());

        assertEquals(TipoResultado.COINCIDENTE,
                resultados.get(0).tipo());
        assertEquals(TipoResultado.DISCREPANTE,
                resultados.get(1).tipo());
        assertEquals(TipoResultado.SOLO_A,
                resultados.get(2).tipo());
        assertEquals(TipoResultado.SOLO_B,
                resultados.get(3).tipo());

        assertEquals(
                "fecha_registro",
                resultados.get(1).camposDiferentes()
        );

        assertSame(aCoin, resultados.get(0).registroA());
        assertSame(bDisc, resultados.get(1).registroB());
        assertSame(aSolo, resultados.get(2).registroA());
        assertSame(bSolo, resultados.get(3).registroB());
    }

    @Test
    void debeConciliarSoloInvalidosDeAmbasFuentes() {
        RegistroOperativo aAlta = invalido(
                Fuente.A, 8,
                "ENV-0010,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo aBaja = invalido(
                Fuente.A, 2,
                "ENV-0011,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo bAlta = invalido(
                Fuente.B, 7,
                "ENV-0012,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo bBaja = invalido(
                Fuente.B, 3,
                "ENV-0013,2026-02-30,1,ENTREGADO"
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.conciliar(
                        List.of(aAlta, aBaja),
                        List.of(bAlta, bBaja)
                );

        assertEquals(4, resultados.size());

        assertSame(aBaja, resultados.get(0).registroA());
        assertSame(aAlta, resultados.get(1).registroA());
        assertSame(bBaja, resultados.get(2).registroB());
        assertSame(bAlta, resultados.get(3).registroB());

        assertEquals(2, contarResultados(
                resultados, TipoResultado.INVALIDO_A
        ));
        assertEquals(2, contarResultados(
                resultados, TipoResultado.INVALIDO_B
        ));

        for (ResultadoConciliacion resultado : resultados) {
            assertNull(resultado.camposDiferentes());
            assertNull(resultado.motivo());
        }
    }

    @Test
    void debeExcluirReferenciasAparentesDeInvalidosEnIntegracion() {
        RegistroOperativo invalidoA = invalido(
                Fuente.A, 2,
                "ENV-0020,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo validoB =
                valido(Fuente.B, 2, "ENV-0020");

        RegistroOperativo validoA =
                valido(Fuente.A, 3, "ENV-0021");

        RegistroOperativo invalidoB = invalido(
                Fuente.B, 3,
                "ENV-0021,2026-02-30,1,ENTREGADO"
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.conciliar(
                        List.of(invalidoA, validoA),
                        List.of(validoB, invalidoB)
                );

        assertEquals(4, resultados.size());

        assertEquals(TipoResultado.SOLO_B,
                resultados.get(0).tipo());
        assertSame(validoB, resultados.get(0).registroB());

        assertEquals(TipoResultado.SOLO_A,
                resultados.get(1).tipo());
        assertSame(validoA, resultados.get(1).registroA());

        assertEquals(TipoResultado.INVALIDO_A,
                resultados.get(2).tipo());
        assertSame(invalidoA, resultados.get(2).registroA());

        assertEquals(TipoResultado.INVALIDO_B,
                resultados.get(3).tipo());
        assertSame(invalidoB, resultados.get(3).registroB());

        assertNull(invalidoA.referenciaEnvio());
        assertNull(invalidoB.referenciaEnvio());
    }

    @Test
    void debeIntegrarDuplicadosEnAmbasFuentesSinSuperposiciones() {
        // ENV-0030 -> 2:0.
        RegistroOperativo a30_1 =
                valido(Fuente.A, 2, "ENV-0030");
        RegistroOperativo a30_2 =
                valido(Fuente.A, 3, "ENV-0030");

        // ENV-0031 -> 0:2.
        RegistroOperativo b31_1 =
                valido(Fuente.B, 2, "ENV-0031");
        RegistroOperativo b31_2 =
                valido(Fuente.B, 3, "ENV-0031");

        // ENV-0032 -> 2:3.
        RegistroOperativo a32_1 =
                valido(Fuente.A, 4, "ENV-0032");
        RegistroOperativo a32_2 =
                valido(Fuente.A, 5, "ENV-0032");

        RegistroOperativo b32_1 =
                valido(Fuente.B, 4, "ENV-0032");
        RegistroOperativo b32_2 =
                valido(Fuente.B, 5, "ENV-0032");
        RegistroOperativo b32_3 =
                valido(Fuente.B, 6, "ENV-0032");

        // ENV-0033 -> pareja unica no ambigua.
        RegistroOperativo a33 =
                valido(Fuente.A, 6, "ENV-0033");
        RegistroOperativo b33 =
                valido(Fuente.B, 7, "ENV-0033");

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.conciliar(
                        List.of(
                                a32_2, a30_2, a33,
                                a32_1, a30_1
                        ),
                        List.of(
                                b32_3, b33, b31_2,
                                b32_1, b31_1, b32_2
                        )
                );

        assertEquals(10, resultados.size());

        assertEquals(4, contarResultados(
                resultados, TipoResultado.AMBIGUA_A
        ));
        assertEquals(5, contarResultados(
                resultados, TipoResultado.AMBIGUA_B
        ));
        assertEquals(1, contarResultados(
                resultados, TipoResultado.COINCIDENTE
        ));

        assertEquals(0, contarResultados(
                resultados, TipoResultado.SOLO_A
        ));
        assertEquals(0, contarResultados(
                resultados, TipoResultado.SOLO_B
        ));
        assertEquals(0, contarResultados(
                resultados, TipoResultado.DISCREPANTE
        ));

        assertSame(a33, resultados.get(9).registroA());
        assertSame(b33, resultados.get(9).registroB());

        assertEquals(
                "Referencia repetida en A (2) y B (3)",
                resultados.get(4).motivo()
        );
    }

    @Test
    void debeVerificarParticipacionExactaPorIdentidad() {
        RegistroOperativo a1 =
                valido(Fuente.A, 2, "ENV-0400");

        RegistroOperativo b1 =
                valido(Fuente.B, 2, "ENV-0400");

        RegistroOperativo a2 =
                valido(Fuente.A, 3, "ENV-0401");

        // Mismo contenido que a1, pero otra instancia:
        // no debe sustituir el registro recibido.
        RegistroOperativo clonNoRecibido =
                valido(Fuente.A, 2, "ENV-0400");

        assertEquals(a1, clonNoRecibido);
        assertNotSame(a1, clonNoRecibido);

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.conciliar(
                        List.of(a1, a2),
                        List.of(b1)
                );

        IdentityHashMap<RegistroOperativo, Integer> ocurrencias =
                new IdentityHashMap<>();

        for (ResultadoConciliacion resultado : resultados) {
            if (resultado.registroA() != null) {
                ocurrencias.merge(
                        resultado.registroA(), 1, Integer::sum
                );
            }

            if (resultado.registroB() != null) {
                ocurrencias.merge(
                        resultado.registroB(), 1, Integer::sum
                );
            }
        }

        assertEquals(3, ocurrencias.size());
        assertEquals(Integer.valueOf(1), ocurrencias.get(a1));
        assertEquals(Integer.valueOf(1), ocurrencias.get(a2));
        assertEquals(Integer.valueOf(1), ocurrencias.get(b1));

        assertFalse(ocurrencias.containsKey(clonNoRecibido));

        assertSame(a1, resultados.get(0).registroA());
        assertSame(b1, resultados.get(0).registroB());
        assertSame(a2, resultados.get(1).registroA());
    }

    @Test
    void debeCumplirBalanceGlobalYConservacionPorFuente() {
        RegistroOperativo aCoin =
                valido(Fuente.A, 2, "ENV-0410");

        RegistroOperativo aDisc =
                valido(Fuente.A, 3, "ENV-0411");

        RegistroOperativo aSolo =
                valido(Fuente.A, 4, "ENV-0412");

        RegistroOperativo aAmb1 =
                valido(Fuente.A, 5, "ENV-0414");

        RegistroOperativo aAmb2 =
                valido(Fuente.A, 6, "ENV-0414");

        RegistroOperativo aInv = invalido(
                Fuente.A, 7,
                "ENV-0415,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo bCoin =
                valido(Fuente.B, 2, "ENV-0410");

        RegistroOperativo bDisc = validoConDatos(
                Fuente.B, 3, "ENV-0411",
                LocalDate.of(2026, 10, 2),
                1, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo bSolo =
                valido(Fuente.B, 4, "ENV-0413");

        RegistroOperativo bAmb =
                valido(Fuente.B, 5, "ENV-0414");

        RegistroOperativo bInv = invalido(
                Fuente.B, 6,
                "ENV-0416,2026-02-30,1,ENTREGADO"
        );

        List<RegistroOperativo> entradaA = List.of(
                aCoin, aDisc, aSolo,
                aAmb1, aAmb2, aInv
        );

        List<RegistroOperativo> entradaB = List.of(
                bCoin, bDisc, bSolo, bAmb, bInv
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.conciliar(
                        entradaA, entradaB
                );

        EnumMap<TipoResultado, Integer> conteos =
                new EnumMap<>(TipoResultado.class);

        for (TipoResultado tipo : TipoResultado.values()) {
            conteos.put(tipo, 0);
        }

        int participacionesA = 0;
        int participacionesB = 0;

        for (ResultadoConciliacion resultado : resultados) {
            conteos.merge(resultado.tipo(), 1, Integer::sum);

            if (resultado.registroA() != null) {
                participacionesA++;
            }

            if (resultado.registroB() != null) {
                participacionesB++;
            }
        }

        int p =
                conteos.get(TipoResultado.COINCIDENTE)
                + conteos.get(TipoResultado.DISCREPANTE);

        int u =
                conteos.get(TipoResultado.SOLO_A)
                + conteos.get(TipoResultado.SOLO_B)
                + conteos.get(TipoResultado.AMBIGUA_A)
                + conteos.get(TipoResultado.AMBIGUA_B)
                + conteos.get(TipoResultado.INVALIDO_A)
                + conteos.get(TipoResultado.INVALIDO_B);

        int fa = entradaA.size();
        int fb = entradaB.size();
        int r = resultados.size();

        assertEquals(6, fa);
        assertEquals(5, fb);
        assertEquals(2, p);
        assertEquals(7, u);
        assertEquals(9, r);

        // Conservacion global.
        assertEquals(fa + fb, 2 * p + u);
        assertEquals(r, p + u);

        int sumaCategorias = conteos.values()
                .stream()
                .mapToInt(Integer::intValue)
                .sum();

        assertEquals(r, sumaCategorias);

        // Conservacion por fuente.
        assertEquals(
                fa,
                p
                + conteos.get(TipoResultado.SOLO_A)
                + conteos.get(TipoResultado.AMBIGUA_A)
                + conteos.get(TipoResultado.INVALIDO_A)
        );

        assertEquals(
                fb,
                p
                + conteos.get(TipoResultado.SOLO_B)
                + conteos.get(TipoResultado.AMBIGUA_B)
                + conteos.get(TipoResultado.INVALIDO_B)
        );

        assertEquals(fa, participacionesA);
        assertEquals(fb, participacionesB);

        assertEquals(8, conteos.size());

        for (TipoResultado tipo : TipoResultado.values()) {
            assertTrue(conteos.get(tipo) > 0);
        }
    }

    @Test
    void debeAplicarOrdenGlobalConReferenciasNulas() {
        RegistroOperativo aPar =
                valido(Fuente.A, 8, "ENV-0500");

        RegistroOperativo bPar =
                valido(Fuente.B, 3, "ENV-0500");

        RegistroOperativo bSolo =
                valido(Fuente.B, 6, "ENV-0501");

        RegistroOperativo aSolo =
                valido(Fuente.A, 5, "ENV-0502");

        RegistroOperativo aInvAlta = invalido(
                Fuente.A, 9,
                "ENV-0999,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo aInvBaja = invalido(
                Fuente.A, 2,
                "ENV-0998,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo bInvAlta = invalido(
                Fuente.B, 9,
                "ENV-0997,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo bInvBaja = invalido(
                Fuente.B, 2,
                "ENV-0996,2026-02-30,1,ENTREGADO"
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.conciliar(
                        List.of(
                                aInvAlta, aSolo,
                                aPar, aInvBaja
                        ),
                        List.of(
                                bInvAlta, bSolo,
                                bInvBaja, bPar
                        )
                );

        assertEquals(7, resultados.size());

        // Primero: resultados con referencia canonica.
        assertSame(aPar, resultados.get(0).registroA());
        assertSame(bPar, resultados.get(0).registroB());

        assertSame(bSolo, resultados.get(1).registroB());
        assertSame(aSolo, resultados.get(2).registroA());

        // Despues: invalidos sin referencia.
        // Fuente A antes de B, linea ascendente.
        assertSame(aInvBaja, resultados.get(3).registroA());
        assertSame(aInvAlta, resultados.get(4).registroA());
        assertSame(bInvBaja, resultados.get(5).registroB());
        assertSame(bInvAlta, resultados.get(6).registroB());

        for (int i = 3; i < resultados.size(); i++) {
            RegistroOperativo registro =
                    resultados.get(i).registroA() != null
                            ? resultados.get(i).registroA()
                            : resultados.get(i).registroB();

            assertNull(registro.referenciaEnvio());
        }
    }

    @Test
    void debeSerDeterministaAntePermutacionesDeEntrada() {
        RegistroOperativo aCoin =
                valido(Fuente.A, 2, "ENV-0600");

        RegistroOperativo aAmb1 =
                valido(Fuente.A, 3, "ENV-0601");

        RegistroOperativo aAmb2 =
                valido(Fuente.A, 4, "ENV-0601");

        RegistroOperativo aSolo =
                valido(Fuente.A, 5, "ENV-0602");

        RegistroOperativo aInv = invalido(
                Fuente.A, 6,
                "ENV-0699,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo bCoin =
                valido(Fuente.B, 2, "ENV-0600");

        RegistroOperativo bAmb =
                valido(Fuente.B, 3, "ENV-0601");

        RegistroOperativo bSolo =
                valido(Fuente.B, 4, "ENV-0603");

        RegistroOperativo bInv = invalido(
                Fuente.B, 5,
                "ENV-0698,2026-02-30,1,ENTREGADO"
        );

        List<ResultadoConciliacion> primera =
                MotorConciliacion.conciliar(
                        List.of(
                                aInv, aSolo, aAmb2,
                                aCoin, aAmb1
                        ),
                        List.of(
                                bSolo, bInv, bCoin, bAmb
                        )
                );

        List<ResultadoConciliacion> segunda =
                MotorConciliacion.conciliar(
                        List.of(
                                aCoin, aAmb1, aSolo,
                                aAmb2, aInv
                        ),
                        List.of(
                                bAmb, bCoin, bInv, bSolo
                        )
                );

        assertEquals(8, primera.size());
        assertEquals(primera, segunda);

        assertSame(aCoin, primera.get(0).registroA());
        assertSame(bCoin, primera.get(0).registroB());

        assertEquals(
                TipoResultado.AMBIGUA_A,
                primera.get(1).tipo()
        );
        assertEquals(
                TipoResultado.AMBIGUA_A,
                primera.get(2).tipo()
        );
        assertEquals(
                TipoResultado.AMBIGUA_B,
                primera.get(3).tipo()
        );

        assertSame(aInv, primera.get(6).registroA());
        assertSame(bInv, primera.get(7).registroB());
    }

    @Test
    void debeRechazarNulosYFuentesIncorrectasEnConciliar() {
        RegistroOperativo validoA =
                valido(Fuente.A, 2, "ENV-0700");

        RegistroOperativo validoB =
                valido(Fuente.B, 2, "ENV-0700");

        RegistroOperativo invalidoB = invalido(
                Fuente.B, 3,
                "ENV-0701,2026-02-30,1,ENTREGADO"
        );

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.conciliar(
                        null, List.of()
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.conciliar(
                        List.of(), null
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.conciliar(
                        Arrays.asList(validoA, null),
                        List.of()
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> MotorConciliacion.conciliar(
                        List.of(),
                        Arrays.asList(validoB, null)
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> MotorConciliacion.conciliar(
                        List.of(validoB),
                        List.of()
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> MotorConciliacion.conciliar(
                        List.of(),
                        List.of(validoA)
                )
        );

        // Tambien se rechaza un invalido de fuente incorrecta.
        assertThrows(
                IllegalArgumentException.class,
                () -> MotorConciliacion.conciliar(
                        List.of(invalidoB),
                        List.of()
                )
        );
    }

    @Test
    void debeRechazarLineasFisicasDuplicadasPorFuente() {
        RegistroOperativo validoA =
                valido(Fuente.A, 2, "ENV-0710");

        RegistroOperativo invalidoA = invalido(
                Fuente.A, 2,
                "ENV-0711,2026-02-30,1,ENTREGADO"
        );

        // Un valido y un invalido no pueden compartir
        // numero de linea en la misma fuente.
        assertThrows(
                IllegalArgumentException.class,
                () -> MotorConciliacion.conciliar(
                        List.of(validoA, invalidoA),
                        List.of()
                )
        );

        RegistroOperativo b1 =
                valido(Fuente.B, 4, "ENV-0712");

        RegistroOperativo b2 =
                valido(Fuente.B, 4, "ENV-0713");

        assertThrows(
                IllegalArgumentException.class,
                () -> MotorConciliacion.conciliar(
                        List.of(),
                        List.of(b1, b2)
                )
        );

        RegistroOperativo invalidoB1 = invalido(
                Fuente.B, 6,
                "ENV-0714,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo invalidoB2 = invalido(
                Fuente.B, 6,
                "ENV-0715,2026-02-30,1,ENTREGADO"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> MotorConciliacion.conciliar(
                        List.of(),
                        List.of(invalidoB1, invalidoB2)
                )
        );

        // El mismo numero de linea en fuentes distintas
        // si esta permitido.
        RegistroOperativo a =
                valido(Fuente.A, 2, "ENV-0716");

        RegistroOperativo b =
                valido(Fuente.B, 2, "ENV-0717");

        List<ResultadoConciliacion> resultados =
                assertDoesNotThrow(
                        () -> MotorConciliacion.conciliar(
                                List.of(a),
                                List.of(b)
                        )
                );

        assertEquals(2, resultados.size());
    }

    @Test
    void debePreservarInstanciasYDevolverListaFinalInmutable() {
        RegistroOperativo a =
                valido(Fuente.A, 2, "ENV-0800");

        RegistroOperativo invalidoA = invalido(
                Fuente.A, 3,
                "ENV-0802,2026-02-30,1,ENTREGADO"
        );

        RegistroOperativo b =
                valido(Fuente.B, 2, "ENV-0800");

        RegistroOperativo soloB =
                valido(Fuente.B, 3, "ENV-0801");

        List<RegistroOperativo> entradaA =
                new ArrayList<>(List.of(a, invalidoA));

        List<RegistroOperativo> entradaB =
                new ArrayList<>(List.of(b, soloB));

        List<RegistroOperativo> copiaA =
                List.copyOf(entradaA);

        List<RegistroOperativo> copiaB =
                List.copyOf(entradaB);

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.conciliar(
                        entradaA, entradaB
                );

        assertEquals(3, resultados.size());

        assertSame(a, resultados.get(0).registroA());
        assertSame(b, resultados.get(0).registroB());
        assertSame(soloB, resultados.get(1).registroB());
        assertSame(invalidoA, resultados.get(2).registroA());

        assertEquals(copiaA, entradaA);
        assertEquals(copiaB, entradaB);

        assertThrows(
                UnsupportedOperationException.class,
                resultados::clear
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> resultados.add(resultados.get(0))
        );

        // La salida conserva las instancias originales
        // aunque posteriormente cambien las listas de entrada.
        entradaA.clear();
        entradaB.clear();

        assertEquals(3, resultados.size());
        assertSame(a, resultados.get(0).registroA());
        assertSame(b, resultados.get(0).registroB());
        assertSame(invalidoA, resultados.get(2).registroA());
    }

    @Test
    void debeReproducirEscenarioBaseDeEspecificacionV10() {
        // Archivo A: cinco registros exactos del caso base.
        RegistroOperativo a1 = validoConDatos(
                Fuente.A, 2, "ENV-0001",
                LocalDate.of(2026, 10, 1),
                2, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo a2 = validoConDatos(
                Fuente.A, 3, "ENV-0002",
                LocalDate.of(2026, 10, 2),
                1, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo a3 = validoConDatos(
                Fuente.A, 4, "ENV-0003",
                LocalDate.of(2026, 10, 3),
                0, EstadoEntrega.PENDIENTE
        );

        RegistroOperativo a4 = validoConDatos(
                Fuente.A, 5, "ENV-0004",
                LocalDate.of(2026, 10, 4),
                3, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo a5 = validoConDatos(
                Fuente.A, 6, "ENV-0005",
                LocalDate.of(2026, 10, 5),
                2, EstadoEntrega.ENTREGADO
        );

        // Archivo B: cinco registros exactos del caso base.
        RegistroOperativo b1 = validoConDatos(
                Fuente.B, 2, "ENV-0001",
                LocalDate.of(2026, 10, 1),
                2, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo b2 = validoConDatos(
                Fuente.B, 3, "ENV-0002",
                LocalDate.of(2026, 10, 3),
                1, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo b3 = validoConDatos(
                Fuente.B, 4, "ENV-0003",
                LocalDate.of(2026, 10, 3),
                1, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo b5 = validoConDatos(
                Fuente.B, 5, "ENV-0005",
                LocalDate.of(2026, 10, 5),
                2, EstadoEntrega.ENTREGADO
        );

        RegistroOperativo b6 = validoConDatos(
                Fuente.B, 6, "ENV-0006",
                LocalDate.of(2026, 10, 6),
                1, EstadoEntrega.ENTREGADO
        );

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.conciliar(
                        List.of(a1, a2, a3, a4, a5),
                        List.of(b1, b2, b3, b5, b6)
                );

        assertEquals(6, resultados.size());

        assertEquals(2, contarResultados(
                resultados, TipoResultado.COINCIDENTE
        ));
        assertEquals(2, contarResultados(
                resultados, TipoResultado.DISCREPANTE
        ));
        assertEquals(1, contarResultados(
                resultados, TipoResultado.SOLO_A
        ));
        assertEquals(1, contarResultados(
                resultados, TipoResultado.SOLO_B
        ));

        // ENV-0001: coincidente.
        assertEquals(TipoResultado.COINCIDENTE,
                resultados.get(0).tipo());
        assertSame(a1, resultados.get(0).registroA());
        assertSame(b1, resultados.get(0).registroB());
        assertNull(resultados.get(0).camposDiferentes());

        // ENV-0002: discrepancia exclusivamente en fecha.
        assertEquals(TipoResultado.DISCREPANTE,
                resultados.get(1).tipo());
        assertSame(a2, resultados.get(1).registroA());
        assertSame(b2, resultados.get(1).registroB());
        assertEquals(
                "fecha_registro",
                resultados.get(1).camposDiferentes()
        );

        // ENV-0003: discrepancia en unidades y estado.
        assertEquals(TipoResultado.DISCREPANTE,
                resultados.get(2).tipo());
        assertSame(a3, resultados.get(2).registroA());
        assertSame(b3, resultados.get(2).registroB());
        assertEquals(
                "unidades,estado",
                resultados.get(2).camposDiferentes()
        );

        // ENV-0004: solo en A.
        assertEquals(TipoResultado.SOLO_A,
                resultados.get(3).tipo());
        assertSame(a4, resultados.get(3).registroA());
        assertNull(resultados.get(3).registroB());

        // ENV-0005: coincidente.
        assertEquals(TipoResultado.COINCIDENTE,
                resultados.get(4).tipo());
        assertSame(a5, resultados.get(4).registroA());
        assertSame(b5, resultados.get(4).registroB());

        // ENV-0006: solo en B.
        assertEquals(TipoResultado.SOLO_B,
                resultados.get(5).tipo());
        assertNull(resultados.get(5).registroA());
        assertSame(b6, resultados.get(5).registroB());

        for (ResultadoConciliacion resultado : resultados) {
            assertNull(resultado.motivo());
        }

        // FA = 5, FB = 5, P = 4, U = 2, R = 6.
        assertEquals(10, 2 * 4 + 2);
        assertEquals(6, 4 + 2);
    }

}
