
package com.conciliayc.domain.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class TiposDominioTest {

    @Test
    void debeDefinirExactamenteDosFuentes() {
        assertArrayEquals(
            new Fuente[] {
                Fuente.A,
                Fuente.B
            },
            Fuente.values()
        );
    }

    @Test
    void debeDefinirExactamenteDosEstadosDeEntrega() {
        assertArrayEquals(
            new EstadoEntrega[] {
                EstadoEntrega.ENTREGADO,
                EstadoEntrega.PENDIENTE
            },
            EstadoEntrega.values()
        );
    }

    @Test
    void debeDefinirExactamenteOchoTiposDeResultado() {
        assertArrayEquals(
            new TipoResultado[] {
                TipoResultado.COINCIDENTE,
                TipoResultado.DISCREPANTE,
                TipoResultado.SOLO_A,
                TipoResultado.SOLO_B,
                TipoResultado.AMBIGUA_A,
                TipoResultado.AMBIGUA_B,
                TipoResultado.INVALIDO_A,
                TipoResultado.INVALIDO_B
            },
            TipoResultado.values()
        );
    }
}
