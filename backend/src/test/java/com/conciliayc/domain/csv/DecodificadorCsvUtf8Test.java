package com.conciliayc.domain.csv;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class DecodificadorCsvUtf8Test {

    @Test
    void debeDecodificarUtf8Valido() {
        String texto = "ENV-0001,2026-10-01,2,ENTREGADO";

        assertEquals(
                texto,
                DecodificadorCsvUtf8.decodificar(
                        texto.getBytes(StandardCharsets.UTF_8)
                )
        );
    }

    @Test
    void debeRetirarBomUtf8Inicial() {
        String texto = "referencia_envio,fecha_registro,unidades,estado";
        byte[] contenido = texto.getBytes(StandardCharsets.UTF_8);

        byte[] conBom = new byte[contenido.length + 3];
        conBom[0] = (byte) 0xEF;
        conBom[1] = (byte) 0xBB;
        conBom[2] = (byte) 0xBF;

        System.arraycopy(
                contenido, 0,
                conBom, 3,
                contenido.length
        );

        assertEquals(
                texto,
                DecodificadorCsvUtf8.decodificar(conBom)
        );
    }

    @Test
    void debePreservarSaltosDeLineaYLineasVacias() {
        String texto = "cabecera\r\nfila1\r\n\r\nfila2\n";

        assertEquals(
                texto,
                DecodificadorCsvUtf8.decodificar(
                        texto.getBytes(StandardCharsets.UTF_8)
                )
        );
    }

    @Test
    void debeRechazarUtf8Invalido() {
        byte[] contenido = {
                (byte) 0xC3,
                (byte) 0x28
        };

        assertThrows(
                IllegalArgumentException.class,
                () -> DecodificadorCsvUtf8.decodificar(contenido)
        );
    }

    @Test
    void debeRechazarCaracterNul() {
        byte[] contenido = "cabecera\0fila"
                .getBytes(StandardCharsets.UTF_8);

        assertThrows(
                IllegalArgumentException.class,
                () -> DecodificadorCsvUtf8.decodificar(contenido)
        );
    }

    @Test
    void debeRechazarMasDeUnMiB() {
        byte[] contenido = new byte[1_048_577];

        assertThrows(
                IllegalArgumentException.class,
                () -> DecodificadorCsvUtf8.decodificar(contenido)
        );
    }

    @Test
    void debeAdmitirExactamenteUnMiB() {
        byte[] contenido = new byte[1_048_576];
        Arrays.fill(contenido, (byte) 'x');

        String resultado =
                DecodificadorCsvUtf8.decodificar(contenido);

        assertEquals(1_048_576, resultado.length());
    }

    @Test
    void debeRechazarEntradaNulaOVacia() {
        assertThrows(
                IllegalArgumentException.class,
                () -> DecodificadorCsvUtf8.decodificar(null)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> DecodificadorCsvUtf8.decodificar(new byte[0])
        );

        byte[] soloBom = {
                (byte) 0xEF,
                (byte) 0xBB,
                (byte) 0xBF
        };

        assertThrows(
                IllegalArgumentException.class,
                () -> DecodificadorCsvUtf8.decodificar(soloBom)
        );
    }
}
