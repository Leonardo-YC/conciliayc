package com.conciliayc.domain.conciliacion;

import com.conciliayc.domain.model.Fuente;
import com.conciliayc.domain.model.RegistroOperativo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.Comparator;
import java.util.TreeSet;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Set;
import com.conciliayc.domain.model.ResultadoConciliacion;
import com.conciliayc.domain.model.TipoResultado;

public final class MotorConciliacion {

    private MotorConciliacion() {
    }

    static Map<String, List<RegistroOperativo>>
            agruparValidosPorReferencia(
                    List<RegistroOperativo> registros,
                    Fuente fuenteEsperada
            ) {
        Objects.requireNonNull(registros, "registros");
        Objects.requireNonNull(fuenteEsperada, "fuenteEsperada");

        SortedMap<String, List<RegistroOperativo>> grupos =
                new TreeMap<>();

        for (RegistroOperativo registro : registros) {
            Objects.requireNonNull(registro, "registro");

            if (registro.fuente() != fuenteEsperada) {
                throw new IllegalArgumentException(
                        "Registro de fuente incorrecta: "
                                + registro.fuente()
                );
            }

            // Las filas invalidas no participan
            // en las frecuencias.
            if (!registro.valido()) {
                continue;
            }

            // La referencia ya es canonica desde E05.4.
            String referencia = Objects.requireNonNull(
                    registro.referenciaEnvio(),
                    "referenciaEnvio"
            );

            grupos.computeIfAbsent(
                    referencia,
                    clave -> new ArrayList<>()
            ).add(registro);
        }

        // Evita que las listas de cada grupo sean modificables.
        grupos.replaceAll(
                (clave, filas) -> List.copyOf(filas)
        );

        // Conserva el orden de TreeMap e impide modificar el mapa.
        return Collections.unmodifiableSortedMap(grupos);
    }

    static List<ResultadoConciliacion> clasificarInvalidos(
        List<RegistroOperativo> registros,
        Fuente fuenteEsperada
    ) {
        Objects.requireNonNull(registros, "registros");
        Objects.requireNonNull(fuenteEsperada, "fuenteEsperada");

        List<ResultadoConciliacion> resultados =
                new ArrayList<>();

        for (RegistroOperativo registro : registros) {
            Objects.requireNonNull(registro, "registro");

            // Validar la fuente de todos los registros,
            // incluso de los registros validos.
            if (registro.fuente() != fuenteEsperada) {
                throw new IllegalArgumentException(
                        "Registro de fuente incorrecta: "
                                + registro.fuente()
                );
            }

            // Este bloque clasifica solamente invalidos.
            if (registro.valido()) {
                continue;
            }

            ResultadoConciliacion resultado;

            if (fuenteEsperada == Fuente.A) {
                resultado = new ResultadoConciliacion(
                        TipoResultado.INVALIDO_A,
                        registro,
                        null,
                        null,
                        null
                );
            } else {
                resultado = new ResultadoConciliacion(
                        TipoResultado.INVALIDO_B,
                        null,
                        registro,
                        null,
                        null
                );
            }

            resultados.add(resultado);
        }

        return List.copyOf(resultados);
    }


    private static boolean esAmbigua(
        int frecuenciaA,
        int frecuenciaB
    ) {
        return frecuenciaA > 1 || frecuenciaB > 1;
    }


    static List<ResultadoConciliacion> clasificarAmbiguos(
        Map<String, List<RegistroOperativo>> gruposA,
        Map<String, List<RegistroOperativo>> gruposB
    ) {
        Objects.requireNonNull(gruposA, "gruposA");
        Objects.requireNonNull(gruposB, "gruposB");

        // Union ordenada de referencias canonicas.
        TreeSet<String> referencias = new TreeSet<>(
                gruposA.keySet()
        );
        referencias.addAll(gruposB.keySet());

        List<ResultadoConciliacion> resultados =
                new ArrayList<>();

        for (String referencia : referencias) {
            List<RegistroOperativo> filasA =
                    gruposA.getOrDefault(referencia, List.of());

            List<RegistroOperativo> filasB =
                    gruposB.getOrDefault(referencia, List.of());

            int nA = filasA.size();
            int nB = filasB.size();

            // Solo se clasifican claves ambiguas.
            if (!esAmbigua(nA, nB)) {
                continue;
            }

            // D-E05.5.3-01: motivo unico por referencia.
            String motivo;

            if (nA > 1 && nB > 1) {
                motivo = "Referencia repetida en A ("
                        + nA + ") y B (" + nB + ")";
            } else if (nA > 1) {
                motivo = "Referencia repetida en A ("
                        + nA + ")";
            } else {
                motivo = "Referencia repetida en B ("
                        + nB + ")";
            }

            // No modificar las listas originales.
            List<RegistroOperativo> ordenadasA =
                    new ArrayList<>(filasA);

            List<RegistroOperativo> ordenadasB =
                    new ArrayList<>(filasB);

            // D-E05.5.3-02: numero fisico ascendente.
            ordenadasA.sort(
                    Comparator.comparingInt(
                            RegistroOperativo::numeroLinea
                    )
            );

            ordenadasB.sort(
                    Comparator.comparingInt(
                            RegistroOperativo::numeroLinea
                    )
            );

            // Fuente A antes que Fuente B.
            for (RegistroOperativo registroA : ordenadasA) {
                resultados.add(
                        new ResultadoConciliacion(
                                TipoResultado.AMBIGUA_A,
                                registroA,
                                null,
                                null,
                                motivo
                        )
                );
            }

            for (RegistroOperativo registroB : ordenadasB) {
                resultados.add(
                        new ResultadoConciliacion(
                                TipoResultado.AMBIGUA_B,
                                null,
                                registroB,
                                null,
                                motivo
                        )
                );
            }
        }

        return List.copyOf(resultados);
    }


    private static String detectarCamposDiferentes(
        RegistroOperativo registroA,
        RegistroOperativo registroB
    ) {
        List<String> diferencias = new ArrayList<>(3);

        // RN-10: orden canonico obligatorio.
        if (!Objects.equals(
                registroA.fechaRegistro(),
                registroB.fechaRegistro()
        )) {
            diferencias.add("fecha_registro");
        }

        if (!Objects.equals(
                registroA.unidades(),
                registroB.unidades()
        )) {
            diferencias.add("unidades");
        }

        if (registroA.estado() != registroB.estado()) {
            diferencias.add("estado");
        }

        if (diferencias.isEmpty()) {
            return null;
        }

        return String.join(",", diferencias);
    }

    static List<ResultadoConciliacion> clasificarParejasUnicas(
        Map<String, List<RegistroOperativo>> gruposA,
        Map<String, List<RegistroOperativo>> gruposB
    ) {
        Objects.requireNonNull(gruposA, "gruposA");
        Objects.requireNonNull(gruposB, "gruposB");

        // Se ordenan las referencias sin alterar los mapas.
        TreeSet<String> referencias = new TreeSet<>(
                gruposA.keySet()
        );

        List<ResultadoConciliacion> resultados =
                new ArrayList<>();

        for (String referencia : referencias) {
            List<RegistroOperativo> filasA =
                    gruposA.getOrDefault(referencia, List.of());

            List<RegistroOperativo> filasB =
                    gruposB.getOrDefault(referencia, List.of());

            // RN-08: exclusivamente correspondencias 1:1.
            if (filasA.size() != 1 || filasB.size() != 1) {
                continue;
            }

            RegistroOperativo registroA = filasA.get(0);
            RegistroOperativo registroB = filasB.get(0);

            // Comprobacion semantica adicional: el constructor
            // de ResultadoConciliacion no garantiza por si
            // solo que una pareja comparta la misma referencia.
            if (
                    !registroA.valido()
                    || !registroB.valido()
                    || registroA.fuente() != Fuente.A
                    || registroB.fuente() != Fuente.B
                    || !referencia.equals(
                            registroA.referenciaEnvio()
                    )
                    || !referencia.equals(
                            registroB.referenciaEnvio()
                    )
            ) {
                throw new IllegalArgumentException(
                        "Pareja 1:1 inconsistente para referencia: "
                                + referencia
                );
            }

            String camposDiferentes =
                    detectarCamposDiferentes(
                            registroA,
                            registroB
                    );

            TipoResultado tipo =
                    camposDiferentes == null
                            ? TipoResultado.COINCIDENTE
                            : TipoResultado.DISCREPANTE;

            resultados.add(
                    new ResultadoConciliacion(
                            tipo,
                            registroA,
                            registroB,
                            camposDiferentes,
                            null
                    )
            );
        }

        return List.copyOf(resultados);
    }


    static List<ResultadoConciliacion> clasificarAusentes(
        Map<String, List<RegistroOperativo>> gruposA,
        Map<String, List<RegistroOperativo>> gruposB
    ) {
        Objects.requireNonNull(gruposA, "gruposA");
        Objects.requireNonNull(gruposB, "gruposB");

        // D-E05.5.5-02: union ordenada de referencias.
        // No se modifican los mapas originales.
        TreeSet<String> referencias = new TreeSet<>(
                gruposA.keySet()
        );
        referencias.addAll(gruposB.keySet());

        List<ResultadoConciliacion> resultados =
                new ArrayList<>();

        for (String referencia : referencias) {
            List<RegistroOperativo> filasA =
                    gruposA.getOrDefault(referencia, List.of());

            List<RegistroOperativo> filasB =
                    gruposB.getOrDefault(referencia, List.of());

            int nA = filasA.size();
            int nB = filasB.size();

            // RN-11: existe un registro unico en A
            // y ninguna contraparte valida en B.
            if (nA == 1 && nB == 0) {
                RegistroOperativo registroA = filasA.get(0);

                // El modelo de resultado no comprueba por si
                // solo la igualdad entre la clave y el registro.
                if (
                        !registroA.valido()
                        || registroA.fuente() != Fuente.A
                        || !referencia.equals(
                                registroA.referenciaEnvio()
                        )
                ) {
                    throw new IllegalArgumentException(
                            "Ausencia SOLO_A inconsistente: "
                                    + referencia
                    );
                }

                resultados.add(
                        new ResultadoConciliacion(
                                TipoResultado.SOLO_A,
                                registroA,
                                null,
                                null,
                                null
                        )
                );
            }

            // RN-11: existe un registro unico en B
            // y ninguna contraparte valida en A.
            else if (nA == 0 && nB == 1) {
                RegistroOperativo registroB = filasB.get(0);

                if (
                        !registroB.valido()
                        || registroB.fuente() != Fuente.B
                        || !referencia.equals(
                                registroB.referenciaEnvio()
                        )
                ) {
                    throw new IllegalArgumentException(
                            "Ausencia SOLO_B inconsistente: "
                                    + referencia
                    );
                }

                resultados.add(
                        new ResultadoConciliacion(
                                TipoResultado.SOLO_B,
                                null,
                                registroB,
                                null,
                                null
                        )
                );
            }

            // Cualquier otra frecuencia queda excluida:
            // 1:1 -> E05.5.4
            // duplicados -> E05.5.3
            // 0:0 -> sin resultado
        }

        return List.copyOf(resultados);
    }


    public static List<ResultadoConciliacion> conciliar(
        List<RegistroOperativo> registrosA,
        List<RegistroOperativo> registrosB
    ) {
        Objects.requireNonNull(registrosA, "registrosA");
        Objects.requireNonNull(registrosB, "registrosB");

        // D-E05.5.6-02: validar todas las entradas antes
        // de ejecutar cualquier clasificador.
        Set<Integer> lineasA = new HashSet<>();

        for (RegistroOperativo registro : registrosA) {
            Objects.requireNonNull(registro, "registro de A");

            if (registro.fuente() != Fuente.A) {
                throw new IllegalArgumentException(
                        "Registro con fuente incorrecta en A, linea "
                                + registro.numeroLinea()
                );
            }

            if (!lineasA.add(registro.numeroLinea())) {
                throw new IllegalArgumentException(
                        "Numero de linea fisica duplicado en A: "
                                + registro.numeroLinea()
                );
            }
        }

        Set<Integer> lineasB = new HashSet<>();

        for (RegistroOperativo registro : registrosB) {
            Objects.requireNonNull(registro, "registro de B");

            if (registro.fuente() != Fuente.B) {
                throw new IllegalArgumentException(
                        "Registro con fuente incorrecta en B, linea "
                                + registro.numeroLinea()
                );
            }

            if (!lineasB.add(registro.numeroLinea())) {
                throw new IllegalArgumentException(
                        "Numero de linea fisica duplicado en B: "
                                + registro.numeroLinea()
                );
            }
        }

        // E05.5.2: clasificar invalidos una vez por fuente.
        List<ResultadoConciliacion> invalidosA =
                clasificarInvalidos(registrosA, Fuente.A);

        List<ResultadoConciliacion> invalidosB =
                clasificarInvalidos(registrosB, Fuente.B);

        // E05.5.1: agrupar validos una vez por fuente.
        Map<String, List<RegistroOperativo>> gruposA =
                agruparValidosPorReferencia(registrosA, Fuente.A);

        Map<String, List<RegistroOperativo>> gruposB =
                agruparValidosPorReferencia(registrosB, Fuente.B);

        // E05.5.3: referencias ambiguas.
        List<ResultadoConciliacion> ambiguos =
                clasificarAmbiguos(gruposA, gruposB);

        // E05.5.4: coincidencias y discrepancias 1:1.
        List<ResultadoConciliacion> parejas =
                clasificarParejasUnicas(gruposA, gruposB);

        // E05.5.5: ausencias 1:0 y 0:1.
        List<ResultadoConciliacion> ausentes =
                clasificarAusentes(gruposA, gruposB);

        // Nueva coleccion: no alterar las listas inmutables
        // generadas por los clasificadores anteriores.
        List<ResultadoConciliacion> resultados =
                new ArrayList<>(
                        registrosA.size() + registrosB.size()
                );

        resultados.addAll(invalidosA);
        resultados.addAll(invalidosB);
        resultados.addAll(ambiguos);
        resultados.addAll(parejas);
        resultados.addAll(ausentes);

        // D-E05.5.6-01: orden canonico global.
        resultados.sort(
                MotorConciliacion::compararResultadosCanonicos
        );

        // D-E05.5.6-03: no devolver una ejecucion
        // que haya perdido o reutilizado registros.
        auditarParticipacionYBalance(
                registrosA,
                registrosB,
                resultados
        );

        return List.copyOf(resultados);
    }


    private static int compararResultadosCanonicos(
        ResultadoConciliacion primero,
        ResultadoConciliacion segundo
    ) {
        // Para una pareja, el representante es A.
        // Para un unilateral, es el registro presente.
        RegistroOperativo registroPrimero =
                primero.registroA() != null
                        ? primero.registroA()
                        : primero.registroB();

        RegistroOperativo registroSegundo =
                segundo.registroA() != null
                        ? segundo.registroA()
                        : segundo.registroB();

        // D-E05.5.6-01: referencias ascendentes;
        // referencias nulas al final.
        int porReferencia = Comparator.<String>nullsLast(
                Comparator.naturalOrder()
        ).compare(
                registroPrimero.referenciaEnvio(),
                registroSegundo.referenciaEnvio()
        );

        if (porReferencia != 0) {
            return porReferencia;
        }

        // Fuente A siempre antes que Fuente B.
        int ordenFuentePrimero =
                registroPrimero.fuente() == Fuente.A ? 0 : 1;

        int ordenFuenteSegundo =
                registroSegundo.fuente() == Fuente.A ? 0 : 1;

        int porFuente = Integer.compare(
                ordenFuentePrimero,
                ordenFuenteSegundo
        );

        if (porFuente != 0) {
            return porFuente;
        }

        return Integer.compare(
                registroPrimero.numeroLinea(),
                registroSegundo.numeroLinea()
        );
    }


    private static void auditarParticipacionYBalance(
        List<RegistroOperativo> registrosA,
        List<RegistroOperativo> registrosB,
        List<ResultadoConciliacion> resultados
    ) {
        // D-E05.5.6-03: contabilizar por identidad,
        // no por equals() del record.
        IdentityHashMap<RegistroOperativo, Integer> pendientes =
                new IdentityHashMap<>();

        for (RegistroOperativo registro : registrosA) {
            Integer anterior = pendientes.put(registro, 1);

            if (anterior != null) {
                throw new IllegalStateException(
                        "Misma instancia repetida en entradas A"
                );
            }
        }

        for (RegistroOperativo registro : registrosB) {
            Integer anterior = pendientes.put(registro, 1);

            if (anterior != null) {
                throw new IllegalStateException(
                        "Misma instancia repetida entre entradas"
                );
            }
        }

        EnumMap<TipoResultado, Integer> conteos =
                new EnumMap<>(TipoResultado.class);

        for (TipoResultado tipo : TipoResultado.values()) {
            conteos.put(tipo, 0);
        }

        int participacionesA = 0;
        int participacionesB = 0;

        for (ResultadoConciliacion resultado : resultados) {
            if (resultado == null) {
                throw new IllegalStateException(
                        "Resultado de conciliacion nulo"
                );
            }

            TipoResultado tipo = resultado.tipo();

            if (tipo == null) {
                throw new IllegalStateException(
                        "Resultado sin tipo"
                );
            }

            conteos.merge(tipo, 1, Integer::sum);

            RegistroOperativo registroA = resultado.registroA();
            RegistroOperativo registroB = resultado.registroB();

            boolean esPareja =
                    tipo == TipoResultado.COINCIDENTE
                    || tipo == TipoResultado.DISCREPANTE;

            if (esPareja) {
                if (registroA == null || registroB == null) {
                    throw new IllegalStateException(
                            "Pareja incompleta en auditoria"
                    );
                }
            } else if ((registroA == null) == (registroB == null)) {
                throw new IllegalStateException(
                        "Resultado unilateral inconsistente"
                );
            }

            if (registroA != null) {
                if (registroA.fuente() != Fuente.A) {
                    throw new IllegalStateException(
                            "Fuente incorrecta en resultado A"
                    );
                }

                Integer restante = pendientes.get(registroA);

                if (restante == null) {
                    throw new IllegalStateException(
                            "Resultado A contiene instancia ajena "
                                    + "a las entradas"
                    );
                }

                if (restante <= 0) {
                    throw new IllegalStateException(
                            "Registro A clasificado mas de una vez, linea "
                                    + registroA.numeroLinea()
                    );
                }

                pendientes.put(registroA, restante - 1);
                participacionesA++;
            }

            if (registroB != null) {
                if (registroB.fuente() != Fuente.B) {
                    throw new IllegalStateException(
                            "Fuente incorrecta en resultado B"
                    );
                }

                Integer restante = pendientes.get(registroB);

                if (restante == null) {
                    throw new IllegalStateException(
                            "Resultado B contiene instancia ajena "
                                    + "a las entradas"
                    );
                }

                if (restante <= 0) {
                    throw new IllegalStateException(
                            "Registro B clasificado mas de una vez, linea "
                                    + registroB.numeroLinea()
                    );
                }

                pendientes.put(registroB, restante - 1);
                participacionesB++;
            }
        }

        // Cada instancia original debe haber participado
        // exactamente tantas veces como aparecio en entrada.
        for (Map.Entry<RegistroOperativo, Integer> entrada
                : pendientes.entrySet()) {

            if (entrada.getValue() != 0) {
                RegistroOperativo registro = entrada.getKey();

                throw new IllegalStateException(
                        "Registro sin clasificar: fuente "
                                + registro.fuente()
                                + ", linea "
                                + registro.numeroLinea()
                );
            }
        }

        int coincidentes =
                conteos.get(TipoResultado.COINCIDENTE);

        int discrepantes =
                conteos.get(TipoResultado.DISCREPANTE);

        int parejas = coincidentes + discrepantes;

        int unilaterales =
                conteos.get(TipoResultado.SOLO_A)
                + conteos.get(TipoResultado.SOLO_B)
                + conteos.get(TipoResultado.AMBIGUA_A)
                + conteos.get(TipoResultado.AMBIGUA_B)
                + conteos.get(TipoResultado.INVALIDO_A)
                + conteos.get(TipoResultado.INVALIDO_B);

        int filasA = registrosA.size();
        int filasB = registrosB.size();
        int totalResultados = resultados.size();

        int sumaCategorias = conteos.values()
                .stream()
                .mapToInt(Integer::intValue)
                .sum();

        // RN-12: conservacion global.
        if (filasA + filasB != 2 * parejas + unilaterales) {
            throw new IllegalStateException(
                    "Balance global de registros inconsistente"
            );
        }

        if (totalResultados != parejas + unilaterales) {
            throw new IllegalStateException(
                    "Balance de resultados inconsistente"
            );
        }

        if (totalResultados != sumaCategorias) {
            throw new IllegalStateException(
                    "Conteo de categorias inconsistente"
            );
        }

        // RN-12: conservacion independiente por fuente.
        int esperadoA =
                parejas
                + conteos.get(TipoResultado.SOLO_A)
                + conteos.get(TipoResultado.AMBIGUA_A)
                + conteos.get(TipoResultado.INVALIDO_A);

        int esperadoB =
                parejas
                + conteos.get(TipoResultado.SOLO_B)
                + conteos.get(TipoResultado.AMBIGUA_B)
                + conteos.get(TipoResultado.INVALIDO_B);

        if (
                filasA != esperadoA
                || participacionesA != filasA
        ) {
            throw new IllegalStateException(
                    "Balance de fuente A inconsistente"
            );
        }

        if (
                filasB != esperadoB
                || participacionesB != filasB
        ) {
            throw new IllegalStateException(
                    "Balance de fuente B inconsistente"
            );
        }
    }

}
