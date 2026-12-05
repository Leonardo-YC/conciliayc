package com.conciliayc.domain.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class RegistroOperativoTest {

    @Test
    void debeRepresentarRegistroValido() {
        RegistroOperativo registro =
                RegistroOperativo.crearValido(
                        Fuente.A,
                        2,
                        "ENV-0001,2026-10-01,2,ENTREGADO",
                        "ENV-0001",
                        LocalDate.of(2026, 10, 1),
                        2,
                        EstadoEntrega.ENTREGADO
                );

        assertTrue(registro.valido());
        assertNull(registro.codigoError());
        assertEquals(Fuente.A, registro.fuente());
        assertEquals(2, registro.numeroLinea());
        assertEquals("ENV-0001", registro.referenciaEnvio());
    }

    @Test
    void debeRepresentarRegistroInvalido() {
        RegistroOperativo registro =
                RegistroOperativo.crearInvalido(
                        Fuente.B,
                        3,
                        "ENV-0002,fecha-mala,1,ENTREGADO",
                        CodigoErrorFila.FECHA_INVALIDA
                );

        assertFalse(registro.valido());
        assertEquals(
                CodigoErrorFila.FECHA_INVALIDA,
                registro.codigoError()
        );
        assertNull(registro.referenciaEnvio());
        assertNull(registro.fechaRegistro());
        assertNull(registro.unidades());
        assertNull(registro.estado());
    }

    @Test
    void debePermitirTextoNuloEnLineaVacia() {
        RegistroOperativo registro =
                RegistroOperativo.crearInvalido(
                        Fuente.A,
                        4,
                        "",
                        CodigoErrorFila.NUMERO_COLUMNAS
                );

        assertFalse(registro.valido());
        assertNull(registro.textoOriginal());
    }

    @Test
    void debeOmitirTextoOriginalDeLineaExcesiva() {
        RegistroOperativo registro =
                RegistroOperativo.crearInvalido(
                        Fuente.A,
                        5,
                        null,
                        CodigoErrorFila.LONGITUD_LINEA
                );

        assertNull(registro.textoOriginal());

        assertThrows(
                IllegalArgumentException.class,
                () -> RegistroOperativo.crearInvalido(
                        Fuente.A,
                        5,
                        "texto no permitido",
                        CodigoErrorFila.LONGITUD_LINEA
                )
        );
    }

    @Test
    void debeRechazarCombinacionesInconsistentes() {
        assertThrows(
                IllegalArgumentException.class,
                () -> RegistroOperativo.crearValido(
                        Fuente.A,
                        2,
                        "ENV-0001,2026-10-01,2,ENTREGADO",
                        "ENV-0001",
                        null,
                        2,
                        EstadoEntrega.ENTREGADO
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new RegistroOperativo(
                        Fuente.A,
                        2,
                        "fila invalida",
                        "ENV-0001",
                        null,
                        null,
                        null,
                        CodigoErrorFila.FECHA_INVALIDA
                )
        );
    }

    @Test
    void debeRechazarNumeroDeLineaAnteriorADos() {
        assertThrows(
                IllegalArgumentException.class,
                () -> RegistroOperativo.crearInvalido(
                        Fuente.B,
                        1,
                        "fila invalida",
                        CodigoErrorFila.REFERENCIA_INVALIDA
                )
        );
    }

    @Test
    void debeRespetarLongitudMaximaSinTruncar() {
        String texto512 = "x".repeat(512);

        RegistroOperativo registro =
                RegistroOperativo.crearInvalido(
                        Fuente.A,
                        2,
                        texto512,
                        CodigoErrorFila.NUMERO_COLUMNAS
                );

        assertEquals(texto512, registro.textoOriginal());

        assertThrows(
                IllegalArgumentException.class,
                () -> RegistroOperativo.crearInvalido(
                        Fuente.A,
                        2,
                        "x".repeat(513),
                        CodigoErrorFila.NUMERO_COLUMNAS
                )
        );
    }

    @Test
    void debeRechazarFuenteNula() {
        assertThrows(
                NullPointerException.class,
                () -> RegistroOperativo.crearInvalido(
                        null,
                        2,
                        "fila invalida",
                        CodigoErrorFila.REFERENCIA_INVALIDA
                )
        );
    }

    @Test
    void debeExigirCodigoErrorParaRegistroInvalido() {
        assertThrows(
                NullPointerException.class,
                () -> RegistroOperativo.crearInvalido(
                        Fuente.A,
                        2,
                        "fila invalida",
                        null
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new RegistroOperativo(
                        Fuente.A,
                        2,
                        "fila invalida",
                        null,
                        null,
                        null,
                        null,
                        null
                )
        );
    }

    @Test
    void debeRechazarRegistroValidoSinTextoOriginal() {
        assertThrows(
                IllegalArgumentException.class,
                () -> RegistroOperativo.crearValido(
                        Fuente.A,
                        2,
                        null,
                        "ENV-0001",
                        LocalDate.of(2026, 10, 1),
                        2,
                        EstadoEntrega.ENTREGADO
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> RegistroOperativo.crearValido(
                        Fuente.A,
                        2,
                        "",
                        "ENV-0001",
                        LocalDate.of(2026, 10, 1),
                        2,
                        EstadoEntrega.ENTREGADO
                )
        );
    }

    @Test
    void debeRechazarTextoNuloParaErroresQueLoRequieren() {
        assertThrows(
                IllegalArgumentException.class,
                () -> RegistroOperativo.crearInvalido(
                        Fuente.B,
                        2,
                        null,
                        CodigoErrorFila.FECHA_INVALIDA
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> RegistroOperativo.crearInvalido(
                        Fuente.B,
                        2,
                        "",
                        CodigoErrorFila.REFERENCIA_INVALIDA
                )
        );
    }

    @Test
    void debeContarCaracteresUnicodeEnLimiteDeLinea() {
        String simbolo = "\uD83D\uDE80";
        String texto512 = simbolo.repeat(512);

        RegistroOperativo registro =
                RegistroOperativo.crearInvalido(
                        Fuente.A,
                        2,
                        texto512,
                        CodigoErrorFila.NUMERO_COLUMNAS
                );

        assertEquals(texto512, registro.textoOriginal());

        assertEquals(
                512,
                registro.textoOriginal().codePointCount(
                        0,
                        registro.textoOriginal().length()
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> RegistroOperativo.crearInvalido(
                        Fuente.A,
                        2,
                        simbolo.repeat(513),
                        CodigoErrorFila.NUMERO_COLUMNAS
                )
        );
    }
}
