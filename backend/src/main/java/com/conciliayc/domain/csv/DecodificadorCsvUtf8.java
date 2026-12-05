package com.conciliayc.domain.csv;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

public final class DecodificadorCsvUtf8 {

    public static final int MAX_BYTES = 1_048_576;

    private DecodificadorCsvUtf8() {
    }

    public static String decodificar(byte[] contenido) {

        if (contenido == null) {
            throw new IllegalArgumentException(
                    "El archivo CSV no puede estar vacio"
            );
        }

        if (contenido.length == 0) {
            throw new ExcepcionGlobalCsv(
                    ExcepcionGlobalCsv.Motivo.ARCHIVO_VACIO,
                    "El archivo CSV no puede estar vacio"
            );
        }

        if (contenido.length > MAX_BYTES) {
            throw new ExcepcionGlobalCsv(
                    ExcepcionGlobalCsv.Motivo.TAMANIO_EXCEDIDO,
                    "El archivo CSV supera 1 MiB"
            );
        }

        String texto;

        try {
            texto = StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(contenido))
                    .toString();

        } catch (CharacterCodingException ex) {
            throw new ExcepcionGlobalCsv(
                    ExcepcionGlobalCsv.Motivo.UTF8_INVALIDO,
                    "El archivo CSV no contiene UTF-8 valido",
                    ex
            );
        }

        // Solo se permite retirar un BOM al comienzo.
        if (texto.startsWith("\uFEFF")) {
            texto = texto.substring(1);
        }

        if (texto.isEmpty()) {
            throw new ExcepcionGlobalCsv(
                    ExcepcionGlobalCsv.Motivo.TEXTO_VACIO,
                    "El archivo CSV no contiene texto"
            );
        }

        if (texto.indexOf('\0') >= 0) {
            throw new ExcepcionGlobalCsv(
                    ExcepcionGlobalCsv.Motivo.CARACTER_NUL,
                    "El archivo CSV contiene un caracter NUL"
            );
        }

        return texto;
    }
}
