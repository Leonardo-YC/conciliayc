package com.conciliayc.domain.model;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CodigoErrorFilaTest {

    @Test
    void debeDefinirLosSieteCodigosEnOrdenDePrioridad() {
        assertArrayEquals(
            new CodigoErrorFila[] {
                CodigoErrorFila.LONGITUD_LINEA,
                CodigoErrorFila.NUMERO_COLUMNAS,
                CodigoErrorFila.REFERENCIA_INVALIDA,
                CodigoErrorFila.FECHA_INVALIDA,
                CodigoErrorFila.UNIDADES_INVALIDAS,
                CodigoErrorFila.ESTADO_INVALIDO,
                CodigoErrorFila.COHERENCIA_ESTADO_UNIDADES
            },
            CodigoErrorFila.values()
        );
    }

    @Test
    void ningunCodigoDebeSuperarCuarentaCaracteres() {
        assertTrue(
            Arrays.stream(CodigoErrorFila.values())
                .allMatch(codigo -> codigo.name().length() <= 40)
        );
    }
}
