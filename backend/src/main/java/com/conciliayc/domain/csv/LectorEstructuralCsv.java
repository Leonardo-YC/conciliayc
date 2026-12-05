package com.conciliayc.domain.csv;

import java.util.ArrayList;
import java.util.List;

public final class LectorEstructuralCsv {

    public static final String ENCABEZADO =
            "referencia_envio,fecha_registro,unidades,estado";

    public static final int MAX_FILAS_DATOS = 1_000;

    private LectorEstructuralCsv() {
    }

    public record LineaCsv(
            int numeroLinea,
            String textoOriginal
    ) {
    }

    public static List<LineaCsv> leer(String textoDecodificado) {

        if (textoDecodificado == null) {
            throw new IllegalArgumentException(
                    "El CSV no contiene encabezado"
            );
        }

        if (textoDecodificado.isEmpty()) {
            throw new ExcepcionGlobalCsv(
                    ExcepcionGlobalCsv.Motivo.ENCABEZADO_INVALIDO,
                    "El CSV no contiene encabezado"
            );
        }

        List<LineaCsv> datos = new ArrayList<>();

        int inicio = 0;
        int numeroLinea = 1;

        for (int i = 0; i < textoDecodificado.length(); i++) {

            char caracter = textoDecodificado.charAt(i);

            if (caracter == '\r') {
                if (i + 1 >= textoDecodificado.length()
                        || textoDecodificado.charAt(i + 1) != '\n') {
                    throw new ExcepcionGlobalCsv(
                            ExcepcionGlobalCsv.Motivo.SALTO_LINEA_INVALIDO,
                            "Salto de linea no admitido"
                    );
                }
            }

            if (caracter == '\n') {
                int fin = i;

                if (i > inicio
                        && textoDecodificado.charAt(i - 1) == '\r') {
                    fin = i - 1;
                }

                incorporarLinea(
                        textoDecodificado.substring(inicio, fin),
                        numeroLinea,
                        datos
                );

                numeroLinea++;
                inicio = i + 1;
            }
        }

        // Si el archivo termina en LF o CRLF,
        // no se agrega una linea terminal artificial.
        if (inicio < textoDecodificado.length()) {
            incorporarLinea(
                    textoDecodificado.substring(inicio),
                    numeroLinea,
                    datos
            );
        }


        if (datos.isEmpty()) {
            throw new ExcepcionGlobalCsv(
                    ExcepcionGlobalCsv.Motivo.SIN_FILAS_DATOS,
                    "El CSV debe contener al menos una fila de datos"
            );
        }

        return List.copyOf(datos);

    }

    private static void incorporarLinea(
            String texto,
            int numeroLinea,
            List<LineaCsv> datos
    ) {
        if (numeroLinea == 1) {
            if (!ENCABEZADO.equals(texto)) {
                throw new ExcepcionGlobalCsv(
                        ExcepcionGlobalCsv.Motivo.ENCABEZADO_INVALIDO,
                        "Encabezado CSV incorrecto"
                );
            }

            return;
        }

        if (datos.size() >= MAX_FILAS_DATOS) {
            throw new ExcepcionGlobalCsv(
                    ExcepcionGlobalCsv.Motivo.EXCESO_FILAS,
                    "El CSV supera el maximo de 1000 filas de datos"
            );
        }

        datos.add(new LineaCsv(numeroLinea, texto));
    }
}
