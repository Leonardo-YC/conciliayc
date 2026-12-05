
package com.conciliayc.domain.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ResultadoConciliacionTest {

    private static RegistroOperativo registroValido(Fuente fuente) {
        return RegistroOperativo.crearValido(
                fuente,
                2,
                "ENV-0001,2026-10-01,2,ENTREGADO",
                "ENV-0001",
                LocalDate.of(2026, 10, 1),
                2,
                EstadoEntrega.ENTREGADO
        );
    }

    private static RegistroOperativo registroInvalido(Fuente fuente) {
        return RegistroOperativo.crearInvalido(
                fuente,
                2,
                "ENV-0001,fecha-mala,2,ENTREGADO",
                CodigoErrorFila.FECHA_INVALIDA
        );
    }

    @Test
    void debeRepresentarCoincidencia() {
        ResultadoConciliacion resultado = new ResultadoConciliacion(
                TipoResultado.COINCIDENTE,
                registroValido(Fuente.A),
                registroValido(Fuente.B),
                null,
                null
        );

        assertEquals(TipoResultado.COINCIDENTE, resultado.tipo());
        assertNotNull(resultado.registroA());
        assertNotNull(resultado.registroB());
        assertNull(resultado.camposDiferentes());
    }

    @Test
    void debeRepresentarDiscrepancia() {
        ResultadoConciliacion resultado = new ResultadoConciliacion(
                TipoResultado.DISCREPANTE,
                registroValido(Fuente.A),
                registroValido(Fuente.B),
                "fecha_registro,estado",
                null
        );

        assertEquals(
                "fecha_registro,estado",
                resultado.camposDiferentes()
        );
    }

    @Test
    void debeRepresentarResultadosUnilaterales() {
        ResultadoConciliacion soloA = new ResultadoConciliacion(
                TipoResultado.SOLO_A,
                registroValido(Fuente.A),
                null,
                null,
                null
        );

        ResultadoConciliacion soloB = new ResultadoConciliacion(
                TipoResultado.SOLO_B,
                null,
                registroValido(Fuente.B),
                null,
                null
        );

        assertNull(soloA.registroB());
        assertNull(soloB.registroA());
    }

    @Test
    void debeRechazarReferenciasIncompatibles() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.COINCIDENTE,
                        registroValido(Fuente.A),
                        null,
                        null,
                        null
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.SOLO_A,
                        registroValido(Fuente.A),
                        registroValido(Fuente.B),
                        null,
                        null
                )
        );
    }

    @Test
    void debeRechazarCamposDiferentesInvalidos() {
        RegistroOperativo a = registroValido(Fuente.A);
        RegistroOperativo b = registroValido(Fuente.B);

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.DISCREPANTE,
                        a, b, null, null
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.DISCREPANTE,
                        a, b, "estado,fecha_registro", null
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.COINCIDENTE,
                        a, b, "estado", null
                )
        );
    }

    @Test
    void debeRechazarFuenteIncorrecta() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.SOLO_A,
                        registroValido(Fuente.B),
                        null,
                        null,
                        null
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.SOLO_B,
                        null,
                        registroValido(Fuente.A),
                        null,
                        null
                )
        );
    }

    @Test
    void debeRespetarLongitudDelMotivo() {
        ResultadoConciliacion resultado = new ResultadoConciliacion(
                TipoResultado.SOLO_A,
                registroValido(Fuente.A),
                null,
                null,
                "x".repeat(200)
        );

        assertEquals(200, resultado.motivo().length());

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.SOLO_A,
                        registroValido(Fuente.A),
                        null,
                        null,
                        "x".repeat(201)
                )
        );
    }

    @Test
    void debePermitirInvalidosConRegistrosInvalidos() {
        ResultadoConciliacion invalidoA =
                new ResultadoConciliacion(
                        TipoResultado.INVALIDO_A,
                        registroInvalido(Fuente.A),
                        null,
                        null,
                        null
                );

        ResultadoConciliacion invalidoB =
                new ResultadoConciliacion(
                        TipoResultado.INVALIDO_B,
                        null,
                        registroInvalido(Fuente.B),
                        null,
                        null
                );

        assertFalse(invalidoA.registroA().valido());
        assertFalse(invalidoB.registroB().valido());
    }

    @Test
    void debeRechazarInvalidosConRegistrosValidos() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.INVALIDO_A,
                        registroValido(Fuente.A),
                        null,
                        null,
                        null
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.INVALIDO_B,
                        null,
                        registroValido(Fuente.B),
                        null,
                        null
                )
        );
    }

    @Test
    void debeRechazarRegistrosInvalidosEnCategoriasNormales() {
        RegistroOperativo validoA = registroValido(Fuente.A);
        RegistroOperativo validoB = registroValido(Fuente.B);
        RegistroOperativo invalidoA = registroInvalido(Fuente.A);
        RegistroOperativo invalidoB = registroInvalido(Fuente.B);

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.COINCIDENTE,
                        invalidoA,
                        validoB,
                        null,
                        null
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.DISCREPANTE,
                        validoA,
                        invalidoB,
                        "fecha_registro",
                        null
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.SOLO_A,
                        invalidoA,
                        null,
                        null,
                        null
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.SOLO_B,
                        null,
                        invalidoB,
                        null,
                        null
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.AMBIGUA_A,
                        invalidoA,
                        null,
                        null,
                        null
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.AMBIGUA_B,
                        null,
                        invalidoB,
                        null,
                        null
                )
        );
    }

    @Test
    void debeAceptarLasOchoCategoriasOficiales() {
        ResultadoConciliacion[] resultados = {
            new ResultadoConciliacion(
                    TipoResultado.COINCIDENTE,
                    registroValido(Fuente.A),
                    registroValido(Fuente.B),
                    null,
                    null
            ),
            new ResultadoConciliacion(
                    TipoResultado.DISCREPANTE,
                    registroValido(Fuente.A),
                    registroValido(Fuente.B),
                    "fecha_registro",
                    null
            ),
            new ResultadoConciliacion(
                    TipoResultado.SOLO_A,
                    registroValido(Fuente.A),
                    null,
                    null,
                    null
            ),
            new ResultadoConciliacion(
                    TipoResultado.SOLO_B,
                    null,
                    registroValido(Fuente.B),
                    null,
                    null
            ),
            new ResultadoConciliacion(
                    TipoResultado.AMBIGUA_A,
                    registroValido(Fuente.A),
                    null,
                    null,
                    "Referencia repetida en A (2)"
            ),
            new ResultadoConciliacion(
                    TipoResultado.AMBIGUA_B,
                    null,
                    registroValido(Fuente.B),
                    null,
                    "Referencia repetida en A (2)"
            ),
            new ResultadoConciliacion(
                    TipoResultado.INVALIDO_A,
                    registroInvalido(Fuente.A),
                    null,
                    null,
                    null
            ),
            new ResultadoConciliacion(
                    TipoResultado.INVALIDO_B,
                    null,
                    registroInvalido(Fuente.B),
                    null,
                    null
            )
        };

        TipoResultado[] tiposObtenidos =
                new TipoResultado[resultados.length];

        for (int i = 0; i < resultados.length; i++) {
            tiposObtenidos[i] = resultados[i].tipo();
        }

        assertArrayEquals(
                TipoResultado.values(),
                tiposObtenidos
        );
    }

    @Test
    void debeAceptarLasSieteCombinacionesCanonicasDeCamposDiferentes() {
        String[] combinacionesPermitidas = {
            "fecha_registro",
            "unidades",
            "estado",
            "fecha_registro,unidades",
            "fecha_registro,estado",
            "unidades,estado",
            "fecha_registro,unidades,estado"
        };

        assertEquals(7, combinacionesPermitidas.length);

        for (String campos : combinacionesPermitidas) {
            ResultadoConciliacion resultado =
                    new ResultadoConciliacion(
                            TipoResultado.DISCREPANTE,
                            registroValido(Fuente.A),
                            registroValido(Fuente.B),
                            campos,
                            null
                    );

            assertEquals(
                    TipoResultado.DISCREPANTE,
                    resultado.tipo()
            );

            assertEquals(
                    campos,
                    resultado.camposDiferentes()
            );
        }
    }

    @Test
    void debeRechazarTipoNulo() {
        assertThrows(
                NullPointerException.class,
                () -> new ResultadoConciliacion(
                        null,
                        registroValido(Fuente.A),
                        registroValido(Fuente.B),
                        null,
                        null
                )
        );
    }

    @Test
    void debeRechazarAmbasReferenciasNulas() {
        for (TipoResultado tipo : TipoResultado.values()) {
            String campos = tipo == TipoResultado.DISCREPANTE
                    ? "fecha_registro"
                    : null;

            assertThrows(
                    IllegalArgumentException.class,
                    () -> new ResultadoConciliacion(
                            tipo,
                            null,
                            null,
                            campos,
                            null
                    ),
                    "Debe rechazar ambas referencias nulas: " + tipo
            );
        }
    }

    @Test
    void debeRechazarReferenciasInvertidas() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.COINCIDENTE,
                        registroValido(Fuente.B),
                        registroValido(Fuente.A),
                        null,
                        null
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.SOLO_A,
                        registroValido(Fuente.B),
                        null,
                        null,
                        null
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.SOLO_B,
                        null,
                        registroValido(Fuente.A),
                        null,
                        null
                )
        );
    }

    @Test
    void debeRechazarCamposDiferentesEnCategoriasNoDiscrepantes() {
        TipoResultado[] categorias = {
                TipoResultado.COINCIDENTE,
                TipoResultado.SOLO_A,
                TipoResultado.SOLO_B,
                TipoResultado.AMBIGUA_A,
                TipoResultado.AMBIGUA_B,
                TipoResultado.INVALIDO_A,
                TipoResultado.INVALIDO_B
        };

        for (TipoResultado tipo : categorias) {
            RegistroOperativo a = switch (tipo) {
                case COINCIDENTE, SOLO_A, AMBIGUA_A ->
                        registroValido(Fuente.A);
                case INVALIDO_A ->
                        registroInvalido(Fuente.A);
                default -> null;
            };

            RegistroOperativo b = switch (tipo) {
                case COINCIDENTE, SOLO_B, AMBIGUA_B ->
                        registroValido(Fuente.B);
                case INVALIDO_B ->
                        registroInvalido(Fuente.B);
                default -> null;
            };

            assertThrows(
                    IllegalArgumentException.class,
                    () -> new ResultadoConciliacion(
                            tipo,
                            a,
                            b,
                            "estado",
                            null
                    ),
                    "Campos diferentes prohibidos para: " + tipo
            );
        }
    }

    @Test
    void debeRechazarCombinacionesNoCanonicas() {
        String[] combinacionesInvalidas = {
                "",
                "estado,fecha_registro",
                "unidades,fecha_registro",
                "fecha_registro,fecha_registro",
                "fecha_registro, unidades",
                "fecha_registro,",
                "referencia_envio"
        };

        RegistroOperativo a = registroValido(Fuente.A);
        RegistroOperativo b = registroValido(Fuente.B);

        for (String campos : combinacionesInvalidas) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> new ResultadoConciliacion(
                            TipoResultado.DISCREPANTE,
                            a,
                            b,
                            campos,
                            null
                    ),
                    "Debe rechazar: " + campos
            );
        }
    }

    @Test
    void debeNormalizarMotivoVacioANull() {
        ResultadoConciliacion resultado =
                new ResultadoConciliacion(
                        TipoResultado.SOLO_A,
                        registroValido(Fuente.A),
                        null,
                        null,
                        ""
                );

        assertNull(resultado.motivo());
    }

    @Test
    void debeConservarMotivosNoVacios() {
        String motivo = "  Referencia repetida en A (2)  ";

        ResultadoConciliacion resultado =
                new ResultadoConciliacion(
                        TipoResultado.AMBIGUA_A,
                        registroValido(Fuente.A),
                        null,
                        null,
                        motivo
                );

        assertEquals(motivo, resultado.motivo());

        ResultadoConciliacion soloEspacios =
                new ResultadoConciliacion(
                        TipoResultado.SOLO_A,
                        registroValido(Fuente.A),
                        null,
                        null,
                        "   "
                );

        assertEquals("   ", soloEspacios.motivo());
    }

    @Test
    void debeRespetarLimiteUnicodeDelMotivo() {
        String simbolo = "\uD83D\uDE80";
        String motivo200 = simbolo.repeat(200);

        ResultadoConciliacion resultado =
                new ResultadoConciliacion(
                        TipoResultado.AMBIGUA_A,
                        registroValido(Fuente.A),
                        null,
                        null,
                        motivo200
                );

        assertEquals(motivo200, resultado.motivo());

        assertEquals(
                200,
                resultado.motivo().codePointCount(
                        0,
                        resultado.motivo().length()
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new ResultadoConciliacion(
                        TipoResultado.AMBIGUA_A,
                        registroValido(Fuente.A),
                        null,
                        null,
                        simbolo.repeat(201)
                )
        );
    }
}
