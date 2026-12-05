package com.conciliayc.domain.csv;

import com.conciliayc.domain.model.Fuente;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class EntradaCsv {

    public static final int MAX_CARACTERES_NOMBRE = 128;

    private final Fuente fuente;
    private final String nombreArchivo;
    private final List<LectorEstructuralCsv.LineaCsv> filas;

    private EntradaCsv(
            Fuente fuente,
            String nombreArchivo,
            List<LectorEstructuralCsv.LineaCsv> filas
    ) {
        this.fuente = fuente;
        this.nombreArchivo = nombreArchivo;
        this.filas = List.copyOf(filas);
    }

    public static EntradaCsv preparar(
            Fuente fuente,
            String nombreOriginal,
            byte[] contenido
    ) {
        Objects.requireNonNull(fuente, "fuente");

        String nombreSaneado = sanearNombre(nombreOriginal);

        String texto =
                DecodificadorCsvUtf8.decodificar(contenido);

        List<LectorEstructuralCsv.LineaCsv> filas =
                LectorEstructuralCsv.leer(texto);

        return new EntradaCsv(
                fuente,
                nombreSaneado,
                filas
        );
    }

    private static String sanearNombre(String nombreOriginal) {

        if (nombreOriginal == null) {
            throw new ExcepcionGlobalCsv(
                    ExcepcionGlobalCsv.Motivo.NOMBRE_AUSENTE,
                    "El nombre del archivo es obligatorio"
            );
        }

        // Acepta separadores Windows y Unix, pero no guarda rutas.
        int ultimaBarra = Math.max(
                nombreOriginal.lastIndexOf('/'),
                nombreOriginal.lastIndexOf('\\')
        );

        String nombreBase =
                nombreOriginal.substring(ultimaBarra + 1);

        // Elimina caracteres de control, no caracteres
        // Unicode normales ni espacios interiores.
        StringBuilder limpio = new StringBuilder();

        nombreBase.codePoints()
                .filter(cp -> !Character.isISOControl(cp))
                .forEach(cp -> limpio.appendCodePoint(cp));

        String nombre = limpio.toString().strip();

        if (nombre.isEmpty()) {
            throw new ExcepcionGlobalCsv(
                    ExcepcionGlobalCsv.Motivo.NOMBRE_INVALIDO,
                    "El nombre del archivo esta vacio"
            );
        }

        int caracteres = nombre.codePointCount(
                0, nombre.length()
        );

        if (caracteres > MAX_CARACTERES_NOMBRE) {
            throw new ExcepcionGlobalCsv(
                    ExcepcionGlobalCsv.Motivo.NOMBRE_INVALIDO,
                    "El nombre supera 128 caracteres"
            );
        }

        if (!nombre.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new ExcepcionGlobalCsv(
                    ExcepcionGlobalCsv.Motivo.EXTENSION_INVALIDA,
                    "El archivo debe tener extension .csv"
            );
        }

        return nombre;
    }

    public Fuente fuente() {
        return fuente;
    }

    public String nombreArchivo() {
        return nombreArchivo;
    }

    public List<LectorEstructuralCsv.LineaCsv> filas() {
        return filas;
    }
}
