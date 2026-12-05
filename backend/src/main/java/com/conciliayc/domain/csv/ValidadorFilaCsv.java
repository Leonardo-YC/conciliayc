package com.conciliayc.domain.csv;

import com.conciliayc.domain.model.CodigoErrorFila;
import com.conciliayc.domain.model.Fuente;
import com.conciliayc.domain.model.RegistroOperativo;

import java.util.Objects;
import java.util.Optional;

import java.util.Locale;
import java.util.regex.Pattern;


import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

import com.conciliayc.domain.model.EstadoEntrega;

import java.util.ArrayList;
import java.util.List;


public final class ValidadorFilaCsv {

    public static final int MAX_CARACTERES_LINEA = 512;


    private static final Pattern PATRON_REFERENCIA =
        Pattern.compile("ENV-[0-9]{4,8}");


    private static final Pattern PATRON_FECHA =
        Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

    private static final DateTimeFormatter FORMATO_FECHA =
        DateTimeFormatter
                .ofPattern("uuuu-MM-dd", Locale.ROOT)
                .withResolverStyle(ResolverStyle.STRICT);

    private static final LocalDate FECHA_MINIMA =
        LocalDate.of(2000, 1, 1);

    private static final LocalDate FECHA_MAXIMA =
        LocalDate.of(2099, 12, 31);


    private static final Pattern PATRON_UNIDADES =
        Pattern.compile("(?:0|[1-9][0-9]{0,2})");

    private static final int MAX_UNIDADES = 500;


    private static final Pattern PATRON_ESTADO_ASCII =
            Pattern.compile("[A-Za-z]+");


    private ValidadorFilaCsv() {
    }

    public static Optional<RegistroOperativo> detectarLongitudExcedida(
            Fuente fuente,
            LectorEstructuralCsv.LineaCsv linea
    ) {
        Objects.requireNonNull(fuente, "fuente");
        Objects.requireNonNull(linea, "linea");

        String texto = Objects.requireNonNull(
                linea.textoOriginal(),
                "textoOriginal"
        );

        int caracteres = texto.codePointCount(
                0,
                texto.length()
        );

        if (caracteres <= MAX_CARACTERES_LINEA) {
            return Optional.empty();
        }

        RegistroOperativo invalido =
                RegistroOperativo.crearInvalido(
                        fuente,
                        linea.numeroLinea(),
                        null,
                        CodigoErrorFila.LONGITUD_LINEA
                );

        return Optional.of(invalido);
    }


    public static Optional<RegistroOperativo> detectarErrorLongitudOColumnas(
            Fuente fuente,
            LectorEstructuralCsv.LineaCsv linea
    ) {
        // Prioridad 1: LONGITUD_LINEA.
        Optional<RegistroOperativo> errorLongitud =
                detectarLongitudExcedida(fuente, linea);

        if (errorLongitud.isPresent()) {
            return errorLongitud;
        }

        // Prioridad 2: NUMERO_COLUMNAS.
        // Se cuentan comas literales, sin interpretar comillas.
        String texto = linea.textoOriginal();

        int numeroColumnas = 1;

        for (int i = 0; i < texto.length(); i++) {
            if (texto.charAt(i) == ',') {
                numeroColumnas++;
            }
        }

        if (numeroColumnas == 4) {
            return Optional.empty();
        }

        RegistroOperativo invalido =
                RegistroOperativo.crearInvalido(
                        fuente,
                        linea.numeroLinea(),
                        texto,
                        CodigoErrorFila.NUMERO_COLUMNAS
                );

        return Optional.of(invalido);
    }


    public static Optional<RegistroOperativo>
            detectarErrorLongitudColumnasOReferencia(
                    Fuente fuente,
                    LectorEstructuralCsv.LineaCsv linea
            ) {

        // Prioridades 1 y 2:
        // LONGITUD_LINEA y NUMERO_COLUMNAS.
        Optional<RegistroOperativo> errorPrevio =
                detectarErrorLongitudOColumnas(fuente, linea);

        if (errorPrevio.isPresent()) {
            return errorPrevio;
        }

        // A partir de aqui sabemos que existen cuatro columnas.
        // El -1 conserva las columnas vacias finales.
        // Las comillas no tienen tratamiento especial.
        String texto = linea.textoOriginal();
        String[] columnas = texto.split(",", -1);

        // Prioridad 3: REFERENCIA_INVALIDA.
        if (normalizarReferencia(columnas[0]).isPresent()) {
            return Optional.empty();
        }

        RegistroOperativo invalido =
                RegistroOperativo.crearInvalido(
                        fuente,
                        linea.numeroLinea(),
                        texto,
                        CodigoErrorFila.REFERENCIA_INVALIDA
                );

        return Optional.of(invalido);
    }

    static Optional<String> normalizarReferencia(
                String referenciaOriginal
        ) {
            if (referenciaOriginal == null) {
                return Optional.empty();
            }

            String normalizada = referenciaOriginal
                    .trim()
                    .toUpperCase(Locale.ROOT);

            if (!PATRON_REFERENCIA.matcher(normalizada).matches()) {
                return Optional.empty();
            }

            return Optional.of(normalizada);
        }


        static Optional<LocalDate> normalizarFecha(
            String fechaOriginal
    ) {
        if (fechaOriginal == null) {
            return Optional.empty();
        }

        String texto = fechaOriginal.trim();

        if (!PATRON_FECHA.matcher(texto).matches()) {
            return Optional.empty();
        }

        try {
            LocalDate fecha = LocalDate.parse(
                    texto,
                    FORMATO_FECHA
            );

            if (fecha.isBefore(FECHA_MINIMA)
                    || fecha.isAfter(FECHA_MAXIMA)) {
                return Optional.empty();
            }

            return Optional.of(fecha);

        } catch (DateTimeParseException ex) {
            return Optional.empty();
        }
    }


    public static Optional<RegistroOperativo> detectarErrorHastaFecha(
        Fuente fuente,
        LectorEstructuralCsv.LineaCsv linea
    ) {
        // Prioridades 1, 2 y 3.
        Optional<RegistroOperativo> errorPrevio =
                detectarErrorLongitudColumnasOReferencia(
                        fuente,
                        linea
                );

        if (errorPrevio.isPresent()) {
            return errorPrevio;
        }

        // Ya sabemos que existen cuatro columnas.
        String texto = linea.textoOriginal();
        String[] columnas = texto.split(",", -1);

        // Prioridad 4: FECHA_INVALIDA.
        if (normalizarFecha(columnas[1]).isPresent()) {
            return Optional.empty();
        }

        RegistroOperativo invalido =
                RegistroOperativo.crearInvalido(
                        fuente,
                        linea.numeroLinea(),
                        texto,
                        CodigoErrorFila.FECHA_INVALIDA
                );

        return Optional.of(invalido);
    }

    static Optional<Integer> normalizarUnidades(
        String unidadesOriginales
    ) {
        if (unidadesOriginales == null) {
            return Optional.empty();
        }

        String texto = unidadesOriginales.trim();

        if (!PATRON_UNIDADES.matcher(texto).matches()) {
            return Optional.empty();
        }

        // El patron garantiza un maximo de tres digitos.
        int unidades = Integer.parseInt(texto);

        if (unidades > MAX_UNIDADES) {
            return Optional.empty();
        }

        return Optional.of(unidades);
    }

    public static Optional<RegistroOperativo> detectarErrorHastaUnidades(
        Fuente fuente,
        LectorEstructuralCsv.LineaCsv linea
    ) {
        // Prioridades 1, 2, 3 y 4.
        Optional<RegistroOperativo> errorPrevio =
                detectarErrorHastaFecha(fuente, linea);

        if (errorPrevio.isPresent()) {
            return errorPrevio;
        }

        // En este punto existen exactamente cuatro columnas.
        String texto = linea.textoOriginal();
        String[] columnas = texto.split(",", -1);

        // Prioridad 5: UNIDADES_INVALIDAS.
        if (normalizarUnidades(columnas[2]).isPresent()) {
            return Optional.empty();
        }

        RegistroOperativo invalido =
                RegistroOperativo.crearInvalido(
                        fuente,
                        linea.numeroLinea(),
                        texto,
                        CodigoErrorFila.UNIDADES_INVALIDAS
                );

        return Optional.of(invalido);
    }

    static Optional<EstadoEntrega> normalizarEstado(
        String estadoOriginal
    ) {
        if (estadoOriginal == null) {
            return Optional.empty();
        }

        String texto = estadoOriginal.trim();

        // Evita aceptar caracteres Unicode que puedan
        // convertirse en letras ASCII al pasar a mayusculas.
        if (!PATRON_ESTADO_ASCII.matcher(texto).matches()) {
            return Optional.empty();
        }

        String normalizado = texto.toUpperCase(Locale.ROOT);

        return switch (normalizado) {
            case "ENTREGADO" ->
                    Optional.of(EstadoEntrega.ENTREGADO);

            case "PENDIENTE" ->
                    Optional.of(EstadoEntrega.PENDIENTE);

            default -> Optional.empty();
        };
    }

    public static Optional<RegistroOperativo> detectarErrorHastaEstado(
        Fuente fuente,
        LectorEstructuralCsv.LineaCsv linea
    ) {
        // Prioridades 1 a 5.
        Optional<RegistroOperativo> errorPrevio =
                detectarErrorHastaUnidades(fuente, linea);

        if (errorPrevio.isPresent()) {
            return errorPrevio;
        }

        // En este punto ya sabemos que hay cuatro columnas.
        String texto = linea.textoOriginal();
        String[] columnas = texto.split(",", -1);

        // Prioridad 6: ESTADO_INVALIDO.
        if (normalizarEstado(columnas[3]).isPresent()) {
            return Optional.empty();
        }

        RegistroOperativo invalido =
                RegistroOperativo.crearInvalido(
                        fuente,
                        linea.numeroLinea(),
                        texto,
                        CodigoErrorFila.ESTADO_INVALIDO
                );

        return Optional.of(invalido);
    }

    public static RegistroOperativo validar(
        Fuente fuente,
        LectorEstructuralCsv.LineaCsv linea
    ) {
        // Prioridades 1 a 6.
        Optional<RegistroOperativo> errorPrevio =
                detectarErrorHastaEstado(fuente, linea);

        if (errorPrevio.isPresent()) {
            return errorPrevio.orElseThrow();
        }

        // Las primeras seis validaciones ya fueron superadas.
        // Existen exactamente cuatro columnas.
        String texto = linea.textoOriginal();
        String[] columnas = texto.split(",", -1);

        // Reutilizamos las normalizaciones aprobadas.
        String referencia = normalizarReferencia(
                columnas[0]
        ).orElseThrow();

        LocalDate fecha = normalizarFecha(
                columnas[1]
        ).orElseThrow();

        int unidades = normalizarUnidades(
                columnas[2]
        ).orElseThrow();

        EstadoEntrega estado = normalizarEstado(
                columnas[3]
        ).orElseThrow();

        // Prioridad 7: COHERENCIA_ESTADO_UNIDADES.
        boolean coherente = switch (estado) {
            case ENTREGADO -> unidades >= 1 && unidades <= 500;
            case PENDIENTE -> unidades == 0;
        };

        if (!coherente) {
            return RegistroOperativo.crearInvalido(
                    fuente,
                    linea.numeroLinea(),
                    texto,
                    CodigoErrorFila.COHERENCIA_ESTADO_UNIDADES
            );
        }

        // Solo aqui se construye el registro valido.
        return RegistroOperativo.crearValido(
                fuente,
                linea.numeroLinea(),
                texto,
                referencia,
                fecha,
                unidades,
                estado
        );
    }


    public static List<RegistroOperativo> validarEntrada(
        EntradaCsv entrada
    ) {
        Objects.requireNonNull(entrada, "entrada");

        List<RegistroOperativo> registros = new ArrayList<>();

        Fuente fuente = entrada.fuente();

        for (LectorEstructuralCsv.LineaCsv linea : entrada.filas()) {
            RegistroOperativo registro = validar(
                    fuente,
                    linea
            );

            registros.add(registro);
        }

        return List.copyOf(registros);
    }

}