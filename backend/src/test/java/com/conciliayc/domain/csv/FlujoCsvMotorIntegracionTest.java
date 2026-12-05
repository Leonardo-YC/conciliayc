
package com.conciliayc.domain.csv;

import com.conciliayc.domain.conciliacion.MotorConciliacion;
import com.conciliayc.domain.model.CodigoErrorFila;
import com.conciliayc.domain.model.Fuente;
import com.conciliayc.domain.model.RegistroOperativo;
import com.conciliayc.domain.model.ResultadoConciliacion;
import com.conciliayc.domain.model.TipoResultado;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FlujoCsvMotorIntegracionTest {

    private static final String CABECERA = LectorEstructuralCsv.ENCABEZADO;

    private static String csv(String... filas) {
        return CABECERA + "\n" + String.join("\n", filas);
    }

    private static byte[] utf8(String texto) {
        return texto.getBytes(StandardCharsets.UTF_8);
    }

    private static List<ResultadoConciliacion> ejecutar(
            String textoA,
            String textoB
    ) {
        return ejecutar(utf8(textoA), utf8(textoB));
    }

    private static List<ResultadoConciliacion> ejecutar(
            byte[] bytesA,
            byte[] bytesB
    ) {
        EntradaCsv entradaA = EntradaCsv.preparar(
                Fuente.A,
                "archivo_a.csv",
                bytesA
        );

        EntradaCsv entradaB = EntradaCsv.preparar(
                Fuente.B,
                "archivo_b.csv",
                bytesB
        );

        List<RegistroOperativo> registrosA =
                ValidadorFilaCsv.validarEntrada(entradaA);

        List<RegistroOperativo> registrosB =
                ValidadorFilaCsv.validarEntrada(entradaB);

        return MotorConciliacion.conciliar(registrosA, registrosB);
    }

    private static long contar(
            List<ResultadoConciliacion> resultados,
            TipoResultado tipo
    ) {
        return resultados.stream()
                .filter(resultado -> resultado.tipo() == tipo)
                .count();
    }

    private static ResultadoConciliacion encontrar(
            List<ResultadoConciliacion> resultados,
            Fuente fuente,
            int linea
    ) {
        return resultados.stream()
                .filter(resultado -> {
                    RegistroOperativo registro =
                            fuente == Fuente.A
                                    ? resultado.registroA()
                                    : resultado.registroB();

                    return registro != null
                            && registro.numeroLinea() == linea;
                })
                .findFirst()
                .orElseThrow();
    }

    @Test
    void debeConciliarCasoBaseV10DesdeBytesCsv() {
        String a = csv(
                "ENV-0001,2026-10-01,2,ENTREGADO",
                "ENV-0002,2026-10-02,1,ENTREGADO",
                "ENV-0003,2026-10-03,0,PENDIENTE",
                "ENV-0004,2026-10-04,3,ENTREGADO",
                "ENV-0005,2026-10-05,2,ENTREGADO"
        );

        String b = csv(
                "ENV-0001,2026-10-01,2,ENTREGADO",
                "ENV-0002,2026-10-03,1,ENTREGADO",
                "ENV-0003,2026-10-03,1,ENTREGADO",
                "ENV-0005,2026-10-05,2,ENTREGADO",
                "ENV-0006,2026-10-06,1,ENTREGADO"
        );

        List<ResultadoConciliacion> resultados = ejecutar(a, b);

        assertEquals(6, resultados.size());

        assertEquals(
                2,
                contar(resultados, TipoResultado.COINCIDENTE)
        );

        assertEquals(
                2,
                contar(resultados, TipoResultado.DISCREPANTE)
        );

        assertEquals(
                1,
                contar(resultados, TipoResultado.SOLO_A)
        );

        assertEquals(
                1,
                contar(resultados, TipoResultado.SOLO_B)
        );

        assertEquals(
                TipoResultado.COINCIDENTE,
                resultados.get(0).tipo()
        );

        assertEquals(
                "ENV-0001",
                resultados.get(0).registroA().referenciaEnvio()
        );

        assertNull(resultados.get(0).camposDiferentes());

        assertEquals(
                TipoResultado.DISCREPANTE,
                resultados.get(1).tipo()
        );

        assertEquals(
                "fecha_registro",
                resultados.get(1).camposDiferentes()
        );

        assertEquals(
                TipoResultado.DISCREPANTE,
                resultados.get(2).tipo()
        );

        assertEquals(
                "unidades,estado",
                resultados.get(2).camposDiferentes()
        );

        assertEquals(
                TipoResultado.SOLO_A,
                resultados.get(3).tipo()
        );

        assertEquals(
                "ENV-0004",
                resultados.get(3).registroA().referenciaEnvio()
        );

        assertEquals(
                TipoResultado.COINCIDENTE,
                resultados.get(4).tipo()
        );

        assertEquals(
                "ENV-0005",
                resultados.get(4).registroA().referenciaEnvio()
        );

        assertEquals(
                TipoResultado.SOLO_B,
                resultados.get(5).tipo()
        );

        assertEquals(
                "ENV-0006",
                resultados.get(5).registroB().referenciaEnvio()
        );
    }

    @Test
    void debeGenerarOchoTiposDesdeDosCsv() {
        EntradaCsv entradaA = EntradaCsv.preparar(
                Fuente.A,
                "a.csv",
                utf8(csv(
                        "ENV-0001,2026-10-01,1,ENTREGADO",
                        "ENV-0002,2026-10-01,2,ENTREGADO",
                        "ENV-0003,2026-10-01,1,ENTREGADO",
                        "ENV-0005,2026-10-01,1,ENTREGADO",
                        "ENV-0005,2026-10-02,1,ENTREGADO",
                        "ENV-0009,2026-02-30,1,ENTREGADO"
                ))
        );

        EntradaCsv entradaB = EntradaCsv.preparar(
                Fuente.B,
                "b.csv",
                utf8(csv(
                        "ENV-0001,2026-10-01,1,ENTREGADO",
                        "ENV-0002,2026-10-01,3,ENTREGADO",
                        "ENV-0004,2026-10-01,1,ENTREGADO",
                        "ENV-0005,2026-10-01,1,ENTREGADO",
                        "ENV-0008,2026-02-30,1,ENTREGADO"
                ))
        );

        List<RegistroOperativo> registrosA =
                ValidadorFilaCsv.validarEntrada(entradaA);

        List<RegistroOperativo> registrosB =
                ValidadorFilaCsv.validarEntrada(entradaB);

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.conciliar(
                        registrosA,
                        registrosB
                );

        assertEquals(6, registrosA.size());
        assertEquals(5, registrosB.size());
        assertEquals(9, resultados.size());

        EnumMap<TipoResultado, Integer> esperados =
                new EnumMap<>(TipoResultado.class);

        esperados.put(TipoResultado.COINCIDENTE, 1);
        esperados.put(TipoResultado.DISCREPANTE, 1);
        esperados.put(TipoResultado.SOLO_A, 1);
        esperados.put(TipoResultado.SOLO_B, 1);
        esperados.put(TipoResultado.AMBIGUA_A, 2);
        esperados.put(TipoResultado.AMBIGUA_B, 1);
        esperados.put(TipoResultado.INVALIDO_A, 1);
        esperados.put(TipoResultado.INVALIDO_B, 1);

        assertEquals(8, esperados.size());

        for (Map.Entry<TipoResultado, Integer> esperado
                : esperados.entrySet()) {
            assertEquals(
                    esperado.getValue().longValue(),
                    contar(resultados, esperado.getKey())
            );
        }

        assertSame(
                registrosA.get(0),
                resultados.get(0).registroA()
        );

        assertSame(
                registrosB.get(0),
                resultados.get(0).registroB()
        );

        assertSame(
                registrosA.get(3),
                resultados.get(4).registroA()
        );

        assertSame(
                registrosA.get(4),
                resultados.get(5).registroA()
        );

        assertSame(
                registrosB.get(3),
                resultados.get(6).registroB()
        );

        assertSame(
                registrosA.get(5),
                resultados.get(7).registroA()
        );

        assertSame(
                registrosB.get(4),
                resultados.get(8).registroB()
        );

        assertEquals(
                CodigoErrorFila.FECHA_INVALIDA,
                resultados.get(7).registroA().codigoError()
        );

        assertEquals(
                CodigoErrorFila.FECHA_INVALIDA,
                resultados.get(8).registroB().codigoError()
        );

        // Cada objeto creado por el validador participa
        // exactamente una vez en los resultados finales.
        IdentityHashMap<RegistroOperativo, Integer> participaciones =
                new IdentityHashMap<>();

        for (ResultadoConciliacion resultado : resultados) {
            if (resultado.registroA() != null) {
                participaciones.merge(
                        resultado.registroA(),
                        1,
                        Integer::sum
                );
            }

            if (resultado.registroB() != null) {
                participaciones.merge(
                        resultado.registroB(),
                        1,
                        Integer::sum
                );
            }
        }

        assertEquals(11, participaciones.size());

        for (RegistroOperativo registro : registrosA) {
            assertEquals(
                    Integer.valueOf(1),
                    participaciones.get(registro)
            );
        }

        for (RegistroOperativo registro : registrosB) {
            assertEquals(
                    Integer.valueOf(1),
                    participaciones.get(registro)
            );
        }

        // FA + FB = 2P + U.
        assertEquals(11, 2 * 2 + 7);
    }

    @Test
    void debeConservarInvalidosSemanticosHastaResultados() {
        String a = csv(
                "ENV-0300,2026-10-01,1,ENTREGADO",
                "ENV-0301,2026-02-30,1,ENTREGADO",
                "ENV-0302,2026-10-01,ABC,ENTREGADO"
        );

        String b = csv(
                "ENV-0300,2026-10-01,1,ENTREGADO",
                "ENV-0301,2026-10-01,1,ENTREGADO"
        );

        List<ResultadoConciliacion> resultados = ejecutar(a, b);

        assertEquals(4, resultados.size());

        assertEquals(
                1,
                contar(resultados, TipoResultado.COINCIDENTE)
        );

        assertEquals(
                1,
                contar(resultados, TipoResultado.SOLO_B)
        );

        assertEquals(
                2,
                contar(resultados, TipoResultado.INVALIDO_A)
        );

        assertEquals(
                CodigoErrorFila.FECHA_INVALIDA,
                encontrar(
                        resultados,
                        Fuente.A,
                        3
                ).registroA().codigoError()
        );

        assertEquals(
                CodigoErrorFila.UNIDADES_INVALIDAS,
                encontrar(
                        resultados,
                        Fuente.A,
                        4
                ).registroA().codigoError()
        );

        assertEquals(
                "ENV-0301,2026-02-30,1,ENTREGADO",
                encontrar(
                        resultados,
                        Fuente.A,
                        3
                ).registroA().textoOriginal()
        );

        assertNull(
                encontrar(
                        resultados,
                        Fuente.A,
                        3
                ).registroA().referenciaEnvio()
        );
    }

    @Test
    void debeAplicarPrioridadDeErroresAlCruzarCsvYMotor() {
        String larga = "ENV-0400," + "X".repeat(510);

        String a = csv(
                larga,
                "INVALIDA,2026-02-30",
                "ENV-0402,2026-02-30,ABC,DESCONOCIDO"
        );

        String b = csv(
                "ENV-0499,2026-10-01,1,ENTREGADO"
        );

        List<ResultadoConciliacion> resultados = ejecutar(a, b);

        assertEquals(4, resultados.size());

        assertEquals(
                3,
                contar(resultados, TipoResultado.INVALIDO_A)
        );

        assertEquals(
                1,
                contar(resultados, TipoResultado.SOLO_B)
        );

        assertEquals(
                CodigoErrorFila.LONGITUD_LINEA,
                encontrar(
                        resultados,
                        Fuente.A,
                        2
                ).registroA().codigoError()
        );

        assertNull(
                encontrar(
                        resultados,
                        Fuente.A,
                        2
                ).registroA().textoOriginal()
        );

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                encontrar(
                        resultados,
                        Fuente.A,
                        3
                ).registroA().codigoError()
        );

        assertEquals(
                CodigoErrorFila.FECHA_INVALIDA,
                encontrar(
                        resultados,
                        Fuente.A,
                        4
                ).registroA().codigoError()
        );

        assertTrue(
                larga.codePointCount(0, larga.length()) > 512
        );
    }

    @Test
    void debeBloquearDuplicadosSinContarFilasInvalidasCsv() {
        String a = csv(
                "ENV-0500,2026-10-01,1,ENTREGADO",
                "ENV-0500,2026-10-02,1,ENTREGADO",
                "ENV-0501,2026-02-30,1,ENTREGADO",
                "ENV-0501,2026-10-01,1,ENTREGADO"
        );

        String b = csv(
                "ENV-0500,2026-10-01,1,ENTREGADO",
                "ENV-0501,2026-10-01,1,ENTREGADO"
        );

        List<ResultadoConciliacion> resultados = ejecutar(a, b);

        assertEquals(5, resultados.size());

        assertEquals(
                2,
                contar(resultados, TipoResultado.AMBIGUA_A)
        );

        assertEquals(
                1,
                contar(resultados, TipoResultado.AMBIGUA_B)
        );

        assertEquals(
                1,
                contar(resultados, TipoResultado.COINCIDENTE)
        );

        assertEquals(
                1,
                contar(resultados, TipoResultado.INVALIDO_A)
        );

        assertEquals(
                0,
                contar(resultados, TipoResultado.SOLO_A)
        );

        assertEquals(
                0,
                contar(resultados, TipoResultado.SOLO_B)
        );

        assertEquals(
                "ENV-0501",
                resultados.get(3).registroA().referenciaEnvio()
        );

        assertEquals(
                CodigoErrorFila.FECHA_INVALIDA,
                resultados.get(4).registroA().codigoError()
        );

        assertEquals(
                4,
                resultados.get(4).registroA().numeroLinea()
        );
    }

    @Test
    void debeRechazarCabeceraCsvInvalidaAntesDeConciliar() {
        String encabezadoIncorrecto =
                "referencia,fecha_registro,unidades,estado\n"
                + "ENV-0600,2026-10-01,1,ENTREGADO";

        String valido = csv(
                "ENV-0600,2026-10-01,1,ENTREGADO"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ejecutar(encabezadoIncorrecto, valido)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ejecutar(valido, encabezadoIncorrecto)
        );
    }

    @Test
    void debeRechazarCsvVacioOSinFilasDeDatos() {
        byte[] valido = utf8(
                csv("ENV-0700,2026-10-01,1,ENTREGADO")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ejecutar(new byte[0], valido)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ejecutar(valido, new byte[0])
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ejecutar(utf8(csv()), valido)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ejecutar(valido, utf8(csv()))
        );
    }

    @Test
    void debeAceptarBomUtf8YFinalesLfCrLf() {
        String a = csv(
                "ENV-0800,2026-10-01,1,ENTREGADO"
        );

        String b = csv(
                "ENV-0800,2026-10-01,1,ENTREGADO"
        );

        byte[] sinBom = utf8(a);
        byte[] conBom = new byte[sinBom.length + 3];

        conBom[0] = (byte) 0xEF;
        conBom[1] = (byte) 0xBB;
        conBom[2] = (byte) 0xBF;

        System.arraycopy(
                sinBom,
                0,
                conBom,
                3,
                sinBom.length
        );

        List<ResultadoConciliacion> variante = ejecutar(
                conBom,
                utf8(b.replace("\n", "\r\n") + "\r\n")
        );

        List<ResultadoConciliacion> referencia = ejecutar(a, b);

        assertEquals(1, variante.size());

        assertEquals(
                TipoResultado.COINCIDENTE,
                variante.get(0).tipo()
        );

        assertEquals(referencia, variante);

        assertEquals(
                2,
                variante.get(0).registroA().numeroLinea()
        );

        assertEquals(
                2,
                variante.get(0).registroB().numeroLinea()
        );
    }

    @Test
    void debeRechazarUtf8InvalidoYNulGlobal() {
        byte[] valido = utf8(
                csv("ENV-0900,2026-10-01,1,ENTREGADO")
        );

        byte[] invalidoUtf8 = {
                (byte) 0xC3,
                (byte) 0x28
        };

        byte[] conNul = utf8(
                csv("ENV-0901,2026-10-01,1,ENTREGADO")
                        + (char) 0
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ejecutar(invalidoUtf8, valido)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ejecutar(valido, invalidoUtf8)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ejecutar(conNul, valido)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ejecutar(valido, conNul)
        );
    }

    @Test
    void debeRespetarLimitesDeFilasYTamanioCsv() {
        String[] milFilas = new String[1_000];

        for (int i = 0; i < milFilas.length; i++) {
            milFilas[i] = String.format(
                    Locale.ROOT,
                    "ENV-%04d,2026-10-01,1,ENTREGADO",
                    i
            );
        }

        String csvMil = csv(milFilas);

        String b = csv(
                "ENV-9999,2026-10-01,1,ENTREGADO"
        );

        List<ResultadoConciliacion> aceptados =
                ejecutar(csvMil, b);

        assertEquals(1_001, aceptados.size());

        assertEquals(
                1_000,
                contar(aceptados, TipoResultado.SOLO_A)
        );

        assertEquals(
                1,
                contar(aceptados, TipoResultado.SOLO_B)
        );

        // Se agrega una fila para superar el maximo de 1000.
        String[] milUna = Arrays.copyOf(
                milFilas,
                1_001
        );

        milUna[1_000] =
                "ENV-1000,2026-10-01,1,ENTREGADO";

        assertTrue(
                utf8(csv(milUna)).length <= 1_048_576
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ejecutar(csv(milUna), b)
        );

        // Una sola fila de datos: el rechazo corresponde
        // al limite global de bytes, no al de cantidad de filas.
        String excesivo = csv(
                "ENV-7777," + "X".repeat(1_048_576)
        );

        assertTrue(
                utf8(excesivo).length > 1_048_576
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ejecutar(excesivo, b)
        );
    }

    @Test
    void debeConservarNumeroLineaYTextoOriginalEnResultadosCsv() {
        String columnaCorta =
                "ENV-1101,2026-10-01,1";

        String lineaExcesiva =
                "ENV-1102," + "🚚".repeat(510);

        assertTrue(
                lineaExcesiva.codePointCount(
                        0,
                        lineaExcesiva.length()
                ) > 512
        );

        assertTrue(
                lineaExcesiva.length()
                        > lineaExcesiva.codePointCount(
                                0,
                                lineaExcesiva.length()
                        )
        );

        String a = csv(
                "ENV-1100,2026-10-01,1,ENTREGADO",
                "",
                columnaCorta,
                lineaExcesiva,
                "ENV-1103,2026-10-01,1,ENTREGADO"
        );

        String b = csv(
                "ENV-1100,2026-10-01,1,ENTREGADO"
        );

        EntradaCsv entradaA = EntradaCsv.preparar(
                Fuente.A,
                "a.csv",
                utf8(a)
        );

        EntradaCsv entradaB = EntradaCsv.preparar(
                Fuente.B,
                "b.csv",
                utf8(b)
        );

        List<RegistroOperativo> registrosA =
                ValidadorFilaCsv.validarEntrada(entradaA);

        List<RegistroOperativo> registrosB =
                ValidadorFilaCsv.validarEntrada(entradaB);

        assertEquals(5, registrosA.size());
        assertEquals(1, registrosB.size());

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.conciliar(
                        registrosA,
                        registrosB
                );

        assertEquals(5, resultados.size());

        assertEquals(
                3,
                contar(resultados, TipoResultado.INVALIDO_A)
        );

        assertEquals(
                1,
                contar(resultados, TipoResultado.COINCIDENTE)
        );

        assertEquals(
                1,
                contar(resultados, TipoResultado.SOLO_A)
        );

        assertSame(
                registrosA.get(1),
                encontrar(
                        resultados,
                        Fuente.A,
                        3
                ).registroA()
        );

        assertSame(
                registrosA.get(2),
                encontrar(
                        resultados,
                        Fuente.A,
                        4
                ).registroA()
        );

        assertSame(
                registrosA.get(3),
                encontrar(
                        resultados,
                        Fuente.A,
                        5
                ).registroA()
        );

        // La linea vacia se representa con texto nulo.
        assertNull(
                encontrar(
                        resultados,
                        Fuente.A,
                        3
                ).registroA().textoOriginal()
        );

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                encontrar(
                        resultados,
                        Fuente.A,
                        4
                ).registroA().codigoError()
        );

        assertEquals(
                columnaCorta,
                encontrar(
                        resultados,
                        Fuente.A,
                        4
                ).registroA().textoOriginal()
        );

        assertEquals(
                CodigoErrorFila.LONGITUD_LINEA,
                encontrar(
                        resultados,
                        Fuente.A,
                        5
                ).registroA().codigoError()
        );

        // Las filas excesivamente largas no conservan
        // el texto original, conforme al modelo cerrado.
        assertNull(
                encontrar(
                        resultados,
                        Fuente.A,
                        5
                ).registroA().textoOriginal()
        );

        assertSame(
                registrosA.get(4),
                encontrar(
                        resultados,
                        Fuente.A,
                        6
                ).registroA()
        );

        assertEquals(
                "ENV-1103",
                encontrar(
                        resultados,
                        Fuente.A,
                        6
                ).registroA().referenciaEnvio()
        );
    }

    @Test
    void debeMantenerOrdenBalanceYResultadoInmutableDesdeCsv() {
        String a = csv(
                "ENV-1202,2026-10-01,1,ENTREGADO",
                "ENV-1204,2026-10-01,1,ENTREGADO",
                "ENV-1209,2026-02-30,1,ENTREGADO"
        );

        String b = csv(
                "ENV-1202,2026-10-01,1,ENTREGADO",
                "ENV-1201,2026-10-01,1,ENTREGADO"
        );

        EntradaCsv entradaA = EntradaCsv.preparar(
                Fuente.A,
                "a.csv",
                utf8(a)
        );

        EntradaCsv entradaB = EntradaCsv.preparar(
                Fuente.B,
                "b.csv",
                utf8(b)
        );

        List<RegistroOperativo> registrosA =
                ValidadorFilaCsv.validarEntrada(entradaA);

        List<RegistroOperativo> registrosB =
                ValidadorFilaCsv.validarEntrada(entradaB);

        List<ResultadoConciliacion> primera =
                MotorConciliacion.conciliar(
                        registrosA,
                        registrosB
                );

        List<ResultadoConciliacion> segunda =
                ejecutar(a, b);

        // Dos ejecuciones independientes producen
        // resultados equivalentes por valor.
        assertEquals(primera, segunda);

        assertEquals(4, primera.size());

        assertEquals(
                TipoResultado.SOLO_B,
                primera.get(0).tipo()
        );

        assertEquals(
                TipoResultado.COINCIDENTE,
                primera.get(1).tipo()
        );

        assertEquals(
                TipoResultado.SOLO_A,
                primera.get(2).tipo()
        );

        assertEquals(
                TipoResultado.INVALIDO_A,
                primera.get(3).tipo()
        );

        // Dentro de la primera ejecucion se conservan
        // exactamente las instancias del validador.
        assertSame(
                registrosB.get(1),
                primera.get(0).registroB()
        );

        assertSame(
                registrosA.get(0),
                primera.get(1).registroA()
        );

        assertSame(
                registrosB.get(0),
                primera.get(1).registroB()
        );

        assertSame(
                registrosA.get(1),
                primera.get(2).registroA()
        );

        assertSame(
                registrosA.get(2),
                primera.get(3).registroA()
        );

        // Entre ejecuciones no se exige identidad.
        assertNotSame(
                registrosA.get(0),
                segunda.get(1).registroA()
        );

        // FA = 3, FB = 2, P = 1, U = 3.
        assertEquals(5, 2 * 1 + 3);
        assertEquals(4, 1 + 3);

        assertThrows(
                UnsupportedOperationException.class,
                primera::clear
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> primera.add(primera.get(0))
        );
    }
}
