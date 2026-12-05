package com.conciliayc.domain.csv;

import org.junit.jupiter.api.Test;

import java.nio.charset.CharacterCodingException;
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

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> DecodificadorCsvUtf8.decodificar(contenido)
        );

        ExcepcionGlobalCsv errorCsv = assertInstanceOf(
                ExcepcionGlobalCsv.class, error
        );

        assertEquals(
                ExcepcionGlobalCsv.Motivo.UTF8_INVALIDO,
                errorCsv.motivo()
        );

        assertEquals(
                "El archivo CSV no contiene UTF-8 valido",
                errorCsv.getMessage()
        );

        assertInstanceOf(
                CharacterCodingException.class,
                errorCsv.getCause()
        );
    }

    @Test
    void debeRechazarCaracterNul() {
        byte[] contenido = "cabecera\0fila"
                .getBytes(StandardCharsets.UTF_8);

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> DecodificadorCsvUtf8.decodificar(contenido)
        );

        ExcepcionGlobalCsv errorCsv = assertInstanceOf(
                ExcepcionGlobalCsv.class, error
        );

        assertEquals(
                ExcepcionGlobalCsv.Motivo.CARACTER_NUL,
                errorCsv.motivo()
        );

        assertEquals(
                "El archivo CSV contiene un caracter NUL",
                errorCsv.getMessage()
        );
    }

    @Test
    void debeRechazarMasDeUnMiB() {
        byte[] contenido = new byte[1_048_577];

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> DecodificadorCsvUtf8.decodificar(contenido)
        );

        ExcepcionGlobalCsv errorCsv = assertInstanceOf(
                ExcepcionGlobalCsv.class, error
        );

        assertEquals(
                ExcepcionGlobalCsv.Motivo.TAMANIO_EXCEDIDO,
                errorCsv.motivo()
        );

        assertEquals(
                "El archivo CSV supera 1 MiB",
                errorCsv.getMessage()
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
        IllegalArgumentException errorNulo = assertThrows(
                IllegalArgumentException.class,
                () -> DecodificadorCsvUtf8.decodificar(null)
        );

        assertFalse(
                errorNulo instanceof ExcepcionGlobalCsv
        );

        IllegalArgumentException errorVacio = assertThrows(
                IllegalArgumentException.class,
                () -> DecodificadorCsvUtf8.decodificar(new byte[0])
        );

        ExcepcionGlobalCsv vacio = assertInstanceOf(
                ExcepcionGlobalCsv.class, errorVacio
        );

        assertEquals(
                ExcepcionGlobalCsv.Motivo.ARCHIVO_VACIO,
                vacio.motivo()
        );

        assertEquals(
                "El archivo CSV no puede estar vacio",
                vacio.getMessage()
        );

        byte[] soloBom = {
                (byte) 0xEF,
                (byte) 0xBB,
                (byte) 0xBF
        };

        IllegalArgumentException errorSoloBom = assertThrows(
                IllegalArgumentException.class,
                () -> DecodificadorCsvUtf8.decodificar(soloBom)
        );

        ExcepcionGlobalCsv textoVacio = assertInstanceOf(
                ExcepcionGlobalCsv.class, errorSoloBom
        );

        assertEquals(
                ExcepcionGlobalCsv.Motivo.TEXTO_VACIO,
                textoVacio.motivo()
        );

        assertEquals(
                "El archivo CSV no contiene texto",
                textoVacio.getMessage()
        );
    }
}
