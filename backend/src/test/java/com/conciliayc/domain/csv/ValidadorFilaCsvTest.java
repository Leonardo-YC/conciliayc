package com.conciliayc.domain.csv;

import com.conciliayc.domain.model.CodigoErrorFila;
import com.conciliayc.domain.model.Fuente;
import com.conciliayc.domain.model.RegistroOperativo;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;

import com.conciliayc.domain.model.EstadoEntrega;


import java.nio.charset.StandardCharsets;
import java.util.List;

class ValidadorFilaCsvTest {

    private static LectorEstructuralCsv.LineaCsv linea(
            int numero,
            String texto
    ) {
        return new LectorEstructuralCsv.LineaCsv(
                numero,
                texto
        );
    }


    private static final String ENCABEZADO_INTEGRACION =
            "referencia_envio,fecha_registro,unidades,estado";

    private static EntradaCsv prepararEntradaIntegrada(
            Fuente fuente,
            String nombreArchivo,
            String contenido
    ) {
        return EntradaCsv.preparar(
                fuente,
                nombreArchivo,
                contenido.getBytes(StandardCharsets.UTF_8)
        );
    }


    @Test
    void debeDetectar513CaracteresAsciiEnFuenteA() {
        Optional<RegistroOperativo> resultado =
                ValidadorFilaCsv.detectarLongitudExcedida(
                        Fuente.A,
                        linea(2, "x".repeat(513))
                );

        assertTrue(resultado.isPresent());

        RegistroOperativo registro = resultado.orElseThrow();

        assertEquals(Fuente.A, registro.fuente());
        assertEquals(2, registro.numeroLinea());
        assertFalse(registro.valido());

        assertEquals(
                CodigoErrorFila.LONGITUD_LINEA,
                registro.codigoError()
        );

        assertNull(registro.textoOriginal());
        assertNull(registro.referenciaEnvio());
        assertNull(registro.fechaRegistro());
        assertNull(registro.unidades());
        assertNull(registro.estado());
    }

    @Test
    void debeDetectar513CaracteresUnicodeEnFuenteB() {
        String simbolo = "\uD83D\uDE80";
        String texto = simbolo.repeat(513);

        assertEquals(1_026, texto.length());
        assertEquals(
                513,
                texto.codePointCount(0, texto.length())
        );

        RegistroOperativo registro =
                ValidadorFilaCsv.detectarLongitudExcedida(
                        Fuente.B,
                        linea(7, texto)
                ).orElseThrow();

        assertEquals(Fuente.B, registro.fuente());
        assertEquals(7, registro.numeroLinea());

        assertEquals(
                CodigoErrorFila.LONGITUD_LINEA,
                registro.codigoError()
        );

        assertNull(registro.textoOriginal());
    }

    @Test
    void debeAdmitirExactamente512CaracteresAsciiYUnicode() {
        String ascii = "x".repeat(512);
        String unicode = "\uD83D\uDE80".repeat(512);

        assertTrue(
                ValidadorFilaCsv.detectarLongitudExcedida(
                        Fuente.A,
                        linea(2, ascii)
                ).isEmpty()
        );

        assertTrue(
                ValidadorFilaCsv.detectarLongitudExcedida(
                        Fuente.B,
                        linea(3, unicode)
                ).isEmpty()
        );
    }

    @Test
    void debeNoClasificarTodaviaErroresDeColumnas() {
        String[] textos = {
                "",
                "uno,dos",
                "a,b,c,d,e",
                "ENV-0001,2026-10-01,2,ENTREGADO"
        };

        for (String texto : textos) {
            assertTrue(
                    ValidadorFilaCsv.detectarLongitudExcedida(
                            Fuente.A,
                            linea(2, texto)
                    ).isEmpty()
            );
        }
    }

    @Test
    void debePriorizarLongitudSobreNumeroDeColumnas() {
        String texto = "x".repeat(513) + ",otro";

        RegistroOperativo registro =
                ValidadorFilaCsv.detectarLongitudExcedida(
                        Fuente.A,
                        linea(8, texto)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.LONGITUD_LINEA,
                registro.codigoError()
        );

        assertEquals(8, registro.numeroLinea());
        assertNull(registro.textoOriginal());
    }

    @Test
    void debeContarEspaciosSinAplicarTrim() {
        String texto = "  " + "x".repeat(511);

        assertEquals(
                513,
                texto.codePointCount(0, texto.length())
        );

        RegistroOperativo registro =
                ValidadorFilaCsv.detectarLongitudExcedida(
                        Fuente.B,
                        linea(9, texto)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.LONGITUD_LINEA,
                registro.codigoError()
        );
    }

    @Test
    void debeRechazarArgumentosNulos() {
        LectorEstructuralCsv.LineaCsv fila =
                linea(2, "x".repeat(513));

        assertThrows(
                NullPointerException.class,
                () -> ValidadorFilaCsv.detectarLongitudExcedida(
                        null,
                        fila
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> ValidadorFilaCsv.detectarLongitudExcedida(
                        Fuente.A,
                        null
                )
        );
    }


    @Test
    void debeRechazarTresColumnas() {
        String texto = "ENV-0001,2026-10-01,2";

        RegistroOperativo registro =
                ValidadorFilaCsv.detectarErrorLongitudOColumnas(
                        Fuente.A,
                        linea(2, texto)
                ).orElseThrow();

        assertEquals(Fuente.A, registro.fuente());
        assertEquals(2, registro.numeroLinea());
        assertFalse(registro.valido());

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                registro.codigoError()
        );

        assertEquals(texto, registro.textoOriginal());

        assertNull(registro.referenciaEnvio());
        assertNull(registro.fechaRegistro());
        assertNull(registro.unidades());
        assertNull(registro.estado());
    }

    @Test
    void debeRechazarCincoColumnas() {
        String texto = "a,b,c,d,e";

        RegistroOperativo registro =
                ValidadorFilaCsv.detectarErrorLongitudOColumnas(
                        Fuente.B,
                        linea(5, texto)
                ).orElseThrow();

        assertEquals(Fuente.B, registro.fuente());
        assertEquals(5, registro.numeroLinea());

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                registro.codigoError()
        );

        assertEquals(texto, registro.textoOriginal());
    }

    @Test
    void debeContarColumnasVaciasSinRechazoPrematuro() {
        String[] filas = {
                "a,,c,d",
                "a,b,c,",
                ",b,c,d",
                ",,,"
        };

        for (String texto : filas) {
            assertTrue(
                    ValidadorFilaCsv.detectarErrorLongitudOColumnas(
                            Fuente.A,
                            linea(2, texto)
                    ).isEmpty(),
                    "La fila tiene cuatro columnas: " + texto
            );
        }
    }

    @Test
    void debeDetectarComaFinalComoColumnaAdicional() {
        String texto = "a,b,c,d,";

        RegistroOperativo registro =
                ValidadorFilaCsv.detectarErrorLongitudOColumnas(
                        Fuente.A,
                        linea(3, texto)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                registro.codigoError()
        );

        assertEquals(texto, registro.textoOriginal());
    }

    @Test
    void debeClasificarLineaVaciaComoNumeroColumnas() {
        RegistroOperativo registro =
                ValidadorFilaCsv.detectarErrorLongitudOColumnas(
                        Fuente.B,
                        linea(6, "")
                ).orElseThrow();

        assertEquals(Fuente.B, registro.fuente());
        assertEquals(6, registro.numeroLinea());

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                registro.codigoError()
        );

        // El modelo normaliza "" a null.
        assertNull(registro.textoOriginal());
        assertFalse(registro.valido());
    }

    @Test
    void debePriorizarLongitudSobreNumeroColumnas() {
        String texto = "x".repeat(513) + ",a,b,c";

        RegistroOperativo registro =
                ValidadorFilaCsv.detectarErrorLongitudOColumnas(
                        Fuente.A,
                        linea(8, texto)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.LONGITUD_LINEA,
                registro.codigoError()
        );

        assertEquals(8, registro.numeroLinea());
        assertNull(registro.textoOriginal());
    }

    @Test
    void debeContarComasLiteralesSinInterpretarComillas() {
        String conComaEntreComillas =
                "\"ENV,0001\",2026-10-01,2,ENTREGADO";

        RegistroOperativo registro =
                ValidadorFilaCsv.detectarErrorLongitudOColumnas(
                        Fuente.A,
                        linea(2, conComaEntreComillas)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                registro.codigoError()
        );

        String cuatroColumnasConComillas =
                "\"ENV-0001\",2026-10-01,2,ENTREGADO";

        assertTrue(
                ValidadorFilaCsv.detectarErrorLongitudOColumnas(
                        Fuente.A,
                        linea(3, cuatroColumnasConComillas)
                ).isEmpty()
        );

        // Las comillas del segundo caso se evaluaran
        // al validar la referencia, en E05.4.3.
    }

    @Test
    void debeAplicarNumeroColumnasEnLimiteDe512Caracteres() {
        String texto = "x".repeat(512);

        assertEquals(
                512,
                texto.codePointCount(0, texto.length())
        );

        RegistroOperativo registro =
                ValidadorFilaCsv.detectarErrorLongitudOColumnas(
                        Fuente.B,
                        linea(9, texto)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                registro.codigoError()
        );

        assertEquals(texto, registro.textoOriginal());
    }


    @Test
    void debeNormalizarReferenciasDeCuatroYOchoDigitos() {
        assertEquals(
                Optional.of("ENV-0001"),
                ValidadorFilaCsv.normalizarReferencia(
                        "  env-0001  "
                )
        );

        assertEquals(
                Optional.of("ENV-12345678"),
                ValidadorFilaCsv.normalizarReferencia(
                        "EnV-12345678"
                )
        );

        assertEquals(
                Optional.of("ENV-0000"),
                ValidadorFilaCsv.normalizarReferencia(
                        "ENV-0000"
                )
        );
    }

    @Test
    void debeAceptarReferenciaSinValidarTodaviaOtrosCampos() {
        String texto =
                "  env-0001  ,fecha-imposible,abc,desconocido";

        assertTrue(
                ValidadorFilaCsv
                        .detectarErrorLongitudColumnasOReferencia(
                                Fuente.A,
                                linea(2, texto)
                        )
                        .isEmpty()
        );

        // Solo se ha validado la referencia.
        // Fecha, unidades y estado siguen pendientes.
    }

    @Test
    void debeRechazarReferenciaNulaVaciaYConEspacios() {
        String[] referenciasInvalidas = {
                null,
                "",
                "   "
        };

        for (String referencia : referenciasInvalidas) {
            assertTrue(
                    ValidadorFilaCsv
                            .normalizarReferencia(referencia)
                            .isEmpty()
            );
        }

        String[] filasInvalidas = {
                ",2026-10-01,2,ENTREGADO",
                "   ,2026-10-01,2,ENTREGADO",
                ",,,"
        };

        for (String texto : filasInvalidas) {
            RegistroOperativo registro =
                    ValidadorFilaCsv
                            .detectarErrorLongitudColumnasOReferencia(
                                    Fuente.A,
                                    linea(2, texto)
                            )
                            .orElseThrow();

            assertEquals(
                    CodigoErrorFila.REFERENCIA_INVALIDA,
                    registro.codigoError()
            );
        }
    }

    @Test
    void debeRechazarCantidadDeDigitosYPrefijosIncorrectos() {
        String[] referenciasInvalidas = {
                "ENV-123",
                "ENV-123456789",
                "ENV-",
                "EN-1234",
                "ENV_1234",
                "EVN-1234",
                "ENV-1234A",
                "ENV-1234.0"
        };

        for (String referencia : referenciasInvalidas) {
            assertTrue(
                    ValidadorFilaCsv
                            .normalizarReferencia(referencia)
                            .isEmpty(),
                    "Referencia inesperadamente aceptada: "
                            + referencia
            );
        }
    }

    @Test
    void debeRechazarEspaciosInternosYCaracteresUnicodeInvalidos() {
        String[] referenciasInvalidas = {
                "ENV-12 34",
                "ENV-1234 5",
                "ENV-\uFF11\uFF12\uFF13\uFF14",
                "\u00C9NV-1234",
                "ENV-1234\uD83D\uDE80",
                "\u2003ENV-1234"
        };

        for (String referencia : referenciasInvalidas) {
            assertTrue(
                    ValidadorFilaCsv
                            .normalizarReferencia(referencia)
                            .isEmpty(),
                    "Referencia inesperadamente aceptada"
            );
        }
    }

    @Test
    void debeTratarLasComillasLiteralmente() {
        String referenciaEntreComillas =
                "\"ENV-0001\",2026-10-01,2,ENTREGADO";

        RegistroOperativo registroReferencia =
                ValidadorFilaCsv
                        .detectarErrorLongitudColumnasOReferencia(
                                Fuente.A,
                                linea(3, referenciaEntreComillas)
                        )
                        .orElseThrow();

        assertEquals(
                CodigoErrorFila.REFERENCIA_INVALIDA,
                registroReferencia.codigoError()
        );

        String comaEntreComillas =
                "\"ENV,0001\",2026-10-01,2,ENTREGADO";

        RegistroOperativo registroColumnas =
                ValidadorFilaCsv
                        .detectarErrorLongitudColumnasOReferencia(
                                Fuente.A,
                                linea(4, comaEntreComillas)
                        )
                        .orElseThrow();

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                registroColumnas.codigoError()
        );
    }

    @Test
    void debeConservarTextoFuenteYLineaDeReferenciaInvalida() {
        String texto =
                " NO-0001 ,2026-10-01,2,ENTREGADO";

        RegistroOperativo registro =
                ValidadorFilaCsv
                        .detectarErrorLongitudColumnasOReferencia(
                                Fuente.B,
                                linea(12, texto)
                        )
                        .orElseThrow();

        assertEquals(Fuente.B, registro.fuente());
        assertEquals(12, registro.numeroLinea());
        assertFalse(registro.valido());

        assertEquals(
                CodigoErrorFila.REFERENCIA_INVALIDA,
                registro.codigoError()
        );

        assertEquals(texto, registro.textoOriginal());
        assertNull(registro.referenciaEnvio());
        assertNull(registro.fechaRegistro());
        assertNull(registro.unidades());
        assertNull(registro.estado());
    }

    @Test
    void debePriorizarLongitudYColumnasSobreReferencia() {
        String demasiadoLarga =
                "x".repeat(513) + ",a,b,c";

        RegistroOperativo errorLongitud =
                ValidadorFilaCsv
                        .detectarErrorLongitudColumnasOReferencia(
                                Fuente.A,
                                linea(2, demasiadoLarga)
                        )
                        .orElseThrow();

        assertEquals(
                CodigoErrorFila.LONGITUD_LINEA,
                errorLongitud.codigoError()
        );

        assertNull(errorLongitud.textoOriginal());

        String columnasIncorrectas =
                "NO-0001,2026-10-01,2";

        RegistroOperativo errorColumnas =
                ValidadorFilaCsv
                        .detectarErrorLongitudColumnasOReferencia(
                                Fuente.A,
                                linea(3, columnasIncorrectas)
                        )
                        .orElseThrow();

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                errorColumnas.codigoError()
        );

        String referenciaIncorrecta =
                "NO-0001,2026-10-01,2,ENTREGADO";

        RegistroOperativo errorReferencia =
                ValidadorFilaCsv
                        .detectarErrorLongitudColumnasOReferencia(
                                Fuente.A,
                                linea(4, referenciaIncorrecta)
                        )
                        .orElseThrow();

        assertEquals(
                CodigoErrorFila.REFERENCIA_INVALIDA,
                errorReferencia.codigoError()
        );
    }

    @Test
    void debeConservarColumnasPosterioresSinValidarlas() {
        String[] filas = {
                "ENV-0001,,,",
                "ENV-1234,fecha,unidades,estado",
                " env-1234 ,2026-99-99,-2,INVALIDO"
        };

        for (String texto : filas) {
            assertTrue(
                    ValidadorFilaCsv
                            .detectarErrorLongitudColumnasOReferencia(
                                    Fuente.B,
                                    linea(5, texto)
                            )
                            .isEmpty()
            );
        }
    }

    @Test
    void debeRechazarArgumentosNulosEnElNuevoMetodo() {
        LectorEstructuralCsv.LineaCsv fila =
                linea(
                        2,
                        "ENV-0001,2026-10-01,2,ENTREGADO"
                );

        assertThrows(
                NullPointerException.class,
                () -> ValidadorFilaCsv
                        .detectarErrorLongitudColumnasOReferencia(
                                null,
                                fila
                        )
        );

        assertThrows(
                NullPointerException.class,
                () -> ValidadorFilaCsv
                        .detectarErrorLongitudColumnasOReferencia(
                                Fuente.A,
                                null
                        )
        );

        assertThrows(
                NullPointerException.class,
                () -> ValidadorFilaCsv
                        .detectarErrorLongitudColumnasOReferencia(
                                Fuente.A,
                                linea(2, null)
                        )
        );
    }


    @Test
    void debeAceptarFechasLimiteYEspaciosExternos() {
        assertEquals(
                Optional.of(LocalDate.of(2000, 1, 1)),
                ValidadorFilaCsv.normalizarFecha(" 2000-01-01 ")
        );

        assertEquals(
                Optional.of(LocalDate.of(2099, 12, 31)),
                ValidadorFilaCsv.normalizarFecha("2099-12-31")
        );

        assertEquals(
                Optional.of(LocalDate.of(2026, 10, 1)),
                ValidadorFilaCsv.normalizarFecha(
                        "\t2026-10-01\t"
                )
        );
    }

    @Test
    void debeAceptarFechasBisiestasReales() {
        String[] fechas = {
                "2000-02-29",
                "2024-02-29",
                "2096-02-29"
        };

        for (String texto : fechas) {
            assertTrue(
                    ValidadorFilaCsv.normalizarFecha(texto)
                            .isPresent(),
                    "Debe aceptar: " + texto
            );
        }
    }

    @Test
    void debeRechazarFechasCalendarioImposibles() {
        String[] fechas = {
                "2026-02-29",
                "2026-02-30",
                "2026-04-31",
                "2026-06-31",
                "2026-00-01",
                "2026-13-01",
                "2026-11-00",
                "2026-11-32"
        };

        for (String texto : fechas) {
            assertTrue(
                    ValidadorFilaCsv.normalizarFecha(texto)
                            .isEmpty(),
                    "Debe rechazar: " + texto
            );
        }
    }

    @Test
    void debeRechazarFechasFueraDelRango() {
        String[] fechas = {
                "1999-12-31",
                "1999-01-01",
                "2100-01-01",
                "2100-12-31"
        };

        for (String texto : fechas) {
            assertTrue(
                    ValidadorFilaCsv.normalizarFecha(texto)
                            .isEmpty(),
                    "Fuera de rango: " + texto
            );
        }
    }

    @Test
    void debeRechazarFormatosAlternativosHorasYZonas() {
        String[] fechas = {
                "2026-1-01",
                "2026-01-1",
                "26-01-01",
                "2026/01/01",
                "20260101",
                "2026-001",
                "2026-01-01T10:30:00",
                "2026-01-01 10:30:00",
                "2026-01-01Z",
                "2026-01-01+05:00"
        };

        for (String texto : fechas) {
            assertTrue(
                    ValidadorFilaCsv.normalizarFecha(texto)
                            .isEmpty(),
                    "Formato no admitido: " + texto
            );
        }
    }

    @Test
    void debeRechazarFechaNulaVaciaYUnicodeInvalido() {
        String[] fechas = {
                null,
                "",
                "   ",
                "２０２６-１０-０１",
                "2026-１０-01",
                "\u20032026-10-01",
                "2026-10-0\u0661",
                "2026-10 01"
        };

        for (String texto : fechas) {
            assertTrue(
                    ValidadorFilaCsv.normalizarFecha(texto)
                            .isEmpty()
            );
        }
    }

    @Test
    void debeCrearErrorFechaConFuenteLineaYTextoOriginal() {
        String texto =
                "ENV-0001,2026-02-30,2,ENTREGADO";

        RegistroOperativo registro =
                ValidadorFilaCsv.detectarErrorHastaFecha(
                        Fuente.B,
                        linea(17, texto)
                ).orElseThrow();

        assertEquals(Fuente.B, registro.fuente());
        assertEquals(17, registro.numeroLinea());
        assertFalse(registro.valido());

        assertEquals(
                CodigoErrorFila.FECHA_INVALIDA,
                registro.codigoError()
        );

        assertEquals(texto, registro.textoOriginal());

        assertNull(registro.referenciaEnvio());
        assertNull(registro.fechaRegistro());
        assertNull(registro.unidades());
        assertNull(registro.estado());
    }

    @Test
    void debePriorizarErroresAnterioresSobreFecha() {
        String longitudIncorrecta =
                "x".repeat(513) + ",2026-02-30,2,ENTREGADO";

        RegistroOperativo errorLongitud =
                ValidadorFilaCsv.detectarErrorHastaFecha(
                        Fuente.A,
                        linea(2, longitudIncorrecta)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.LONGITUD_LINEA,
                errorLongitud.codigoError()
        );

        String columnasIncorrectas =
                "NO-0001,2026-02-30,2";

        RegistroOperativo errorColumnas =
                ValidadorFilaCsv.detectarErrorHastaFecha(
                        Fuente.A,
                        linea(3, columnasIncorrectas)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                errorColumnas.codigoError()
        );

        String referenciaIncorrecta =
                "NO-0001,2026-02-30,2,ENTREGADO";

        RegistroOperativo errorReferencia =
                ValidadorFilaCsv.detectarErrorHastaFecha(
                        Fuente.A,
                        linea(4, referenciaIncorrecta)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.REFERENCIA_INVALIDA,
                errorReferencia.codigoError()
        );

        String soloFechaIncorrecta =
                "ENV-0001,2026-02-30,2,ENTREGADO";

        RegistroOperativo errorFecha =
                ValidadorFilaCsv.detectarErrorHastaFecha(
                        Fuente.A,
                        linea(5, soloFechaIncorrecta)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.FECHA_INVALIDA,
                errorFecha.codigoError()
        );
    }

    @Test
    void debeNoValidarUnidadesNiEstadoTodavia() {
        String texto =
                "env-0001,2026-10-01,unidades-invalidas,estado-invalido";

        assertTrue(
                ValidadorFilaCsv.detectarErrorHastaFecha(
                        Fuente.A,
                        linea(2, texto)
                ).isEmpty()
        );
    }

    @Test
    void debeRechazarFechaVaciaEnFilaDeCuatroColumnas() {
        String[] filas = {
                "ENV-0001,,2,ENTREGADO",
                "ENV-0001,   ,2,ENTREGADO"
        };

        for (String texto : filas) {
            RegistroOperativo registro =
                    ValidadorFilaCsv.detectarErrorHastaFecha(
                            Fuente.B,
                            linea(6, texto)
                    ).orElseThrow();

            assertEquals(
                    CodigoErrorFila.FECHA_INVALIDA,
                    registro.codigoError()
            );

            assertEquals(texto, registro.textoOriginal());
            assertEquals(6, registro.numeroLinea());
        }
    }

    @Test
    void debeAceptarLimitesYEspaciosExternosDeUnidades() {
        assertEquals(
                Optional.of(0),
                ValidadorFilaCsv.normalizarUnidades("0")
        );

        assertEquals(
                Optional.of(1),
                ValidadorFilaCsv.normalizarUnidades("1")
        );

        assertEquals(
                Optional.of(499),
                ValidadorFilaCsv.normalizarUnidades("499")
        );

        assertEquals(
                Optional.of(500),
                ValidadorFilaCsv.normalizarUnidades("500")
        );

        assertEquals(
                Optional.of(25),
                ValidadorFilaCsv.normalizarUnidades(" 25 ")
        );

        assertEquals(
                Optional.of(0),
                ValidadorFilaCsv.normalizarUnidades("\t0\t")
        );
    }

    @Test
    void debeRechazarUnidadesFueraDeRango() {
        String[] valores = {
                "501",
                "999",
                "1000",
                "9999"
        };

        for (String valor : valores) {
            assertTrue(
                    ValidadorFilaCsv.normalizarUnidades(valor)
                            .isEmpty(),
                    "Debe rechazar: " + valor
            );
        }
    }

    @Test
    void debeRechazarUnidadesNulasVaciasYEnBlanco() {
        String[] valores = {
                null,
                "",
                " ",
                "   ",
                "\t"
        };

        for (String valor : valores) {
            assertTrue(
                    ValidadorFilaCsv.normalizarUnidades(valor)
                            .isEmpty()
            );
        }
    }

    @Test
    void debeRechazarSignosDecimalesYNotacionesAlternativas() {
        String[] valores = {
                "+1",
                "-1",
                "+0",
                "-0",
                "1.0",
                "1,0",
                "1e2",
                "0x10",
                ".5"
        };

        for (String valor : valores) {
            assertTrue(
                    ValidadorFilaCsv.normalizarUnidades(valor)
                            .isEmpty(),
                    "Formato no admitido: " + valor
            );
        }
    }

    @Test
    void debeRechazarCerosIniciales() {
        String[] valores = {
                "00",
                "01",
                "001",
                "0500",
                "000",
                "0000000",
                " 001 "
        };

        for (String valor : valores) {
            assertTrue(
                    ValidadorFilaCsv.normalizarUnidades(valor)
                            .isEmpty(),
                    "Ceros iniciales: " + valor
            );
        }
    }

    @Test
    void debeRechazarLetrasEspaciosInternosYDigitosUnicode() {
        String[] valores = {
                "1a",
                "a1",
                "1 0",
                "1\t0",
                "\uFF11\uFF12\uFF13",
                "\u0661\u0662\u0663",
                "1\u00A02",
                "\u00A012"
        };

        for (String valor : valores) {
            assertTrue(
                    ValidadorFilaCsv.normalizarUnidades(valor)
                            .isEmpty(),
                    "Valor no admitido"
            );
        }
    }

    @Test
    void debeRechazarNumerosMuyLargosSinDesbordamiento() {
        String numeroMuyLargo = "9".repeat(10_000);

        assertTrue(
                ValidadorFilaCsv.normalizarUnidades(
                        numeroMuyLargo
                ).isEmpty()
        );

        // La fila completa sigue dentro de 512 caracteres.
        String texto = "ENV-0001,2026-10-01,"
                + "9".repeat(470)
                + ",ENTREGADO";

        assertTrue(
                texto.codePointCount(0, texto.length()) <= 512
        );

        RegistroOperativo registro =
                ValidadorFilaCsv.detectarErrorHastaUnidades(
                        Fuente.A,
                        linea(2, texto)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.UNIDADES_INVALIDAS,
                registro.codigoError()
        );

        assertEquals(texto, registro.textoOriginal());
    }

    @Test
    void debeCrearErrorUnidadesConFuenteLineaYTextoOriginal() {
        String texto =
                "ENV-0001,2026-10-01,501,ENTREGADO";

        RegistroOperativo registro =
                ValidadorFilaCsv.detectarErrorHastaUnidades(
                        Fuente.B,
                        linea(14, texto)
                ).orElseThrow();

        assertEquals(Fuente.B, registro.fuente());
        assertEquals(14, registro.numeroLinea());
        assertFalse(registro.valido());

        assertEquals(
                CodigoErrorFila.UNIDADES_INVALIDAS,
                registro.codigoError()
        );

        assertEquals(texto, registro.textoOriginal());

        assertNull(registro.referenciaEnvio());
        assertNull(registro.fechaRegistro());
        assertNull(registro.unidades());
        assertNull(registro.estado());
    }

    @Test
    void debePriorizarErroresAnterioresSobreUnidades() {
        String textoLargo =
                "x".repeat(513) + ",fecha,501,ENTREGADO";

        RegistroOperativo errorLongitud =
                ValidadorFilaCsv.detectarErrorHastaUnidades(
                        Fuente.A,
                        linea(2, textoLargo)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.LONGITUD_LINEA,
                errorLongitud.codigoError()
        );

        String columnasIncorrectas =
                "NO-0001,2026-02-30,501";

        RegistroOperativo errorColumnas =
                ValidadorFilaCsv.detectarErrorHastaUnidades(
                        Fuente.A,
                        linea(3, columnasIncorrectas)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                errorColumnas.codigoError()
        );

        String referenciaIncorrecta =
                "NO-0001,2026-02-30,501,ENTREGADO";

        RegistroOperativo errorReferencia =
                ValidadorFilaCsv.detectarErrorHastaUnidades(
                        Fuente.A,
                        linea(4, referenciaIncorrecta)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.REFERENCIA_INVALIDA,
                errorReferencia.codigoError()
        );

        String fechaIncorrecta =
                "ENV-0001,2026-02-30,501,ENTREGADO";

        RegistroOperativo errorFecha =
                ValidadorFilaCsv.detectarErrorHastaUnidades(
                        Fuente.A,
                        linea(5, fechaIncorrecta)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.FECHA_INVALIDA,
                errorFecha.codigoError()
        );

        String unidadesIncorrectas =
                "ENV-0001,2026-10-01,501,ENTREGADO";

        RegistroOperativo errorUnidades =
                ValidadorFilaCsv.detectarErrorHastaUnidades(
                        Fuente.A,
                        linea(6, unidadesIncorrectas)
                ).orElseThrow();

        assertEquals(
                CodigoErrorFila.UNIDADES_INVALIDAS,
                errorUnidades.codigoError()
        );
    }

    @Test
    void debeNoValidarEstadoNiCoherenciaTodavia() {
        String[] filas = {
                "ENV-0001,2026-10-01,0,ENTREGADO",
                "ENV-0002,2026-10-01,500,PENDIENTE",
                "ENV-0003,2026-10-01,1,DESCONOCIDO",
                "env-0004,2026-10-01, 25 ,entregado"
        };

        for (String texto : filas) {
            assertTrue(
                    ValidadorFilaCsv.detectarErrorHastaUnidades(
                            Fuente.B,
                            linea(7, texto)
                    ).isEmpty(),
                    "No debe validar estado o coherencia: " + texto
            );
        }
    }

    @Test
    void debeNormalizarLosDosEstadosPermitidos() {
        assertEquals(
                Optional.of(EstadoEntrega.ENTREGADO),
                ValidadorFilaCsv.normalizarEstado("ENTREGADO")
        );

        assertEquals(
                Optional.of(EstadoEntrega.ENTREGADO),
                ValidadorFilaCsv.normalizarEstado("entregado")
        );

        assertEquals(
                Optional.of(EstadoEntrega.ENTREGADO),
                ValidadorFilaCsv.normalizarEstado(" EnTrEgAdO ")
        );

        assertEquals(
                Optional.of(EstadoEntrega.PENDIENTE),
                ValidadorFilaCsv.normalizarEstado("PENDIENTE")
        );

        assertEquals(
                Optional.of(EstadoEntrega.PENDIENTE),
                ValidadorFilaCsv.normalizarEstado("pendiente")
        );

        assertEquals(
                Optional.of(EstadoEntrega.PENDIENTE),
                ValidadorFilaCsv.normalizarEstado("\tPeNdIeNtE\t")
        );
    }

    @Test
    void debeRechazarEstadoNuloVacioYEnBlanco() {
        String[] estados = {
                null,
                "",
                " ",
                "   ",
                "\t"
        };

        for (String estado : estados) {
            assertTrue(
                    ValidadorFilaCsv.normalizarEstado(estado)
                            .isEmpty()
            );
        }
    }

    @Test
    void debeRechazarEstadosDesconocidosYAbreviaciones() {
        String[] estados = {
                "ENTREGA",
                "ENTREG",
                "PEND",
                "ENVIADO",
                "CANCELADO",
                "FINALIZADO",
                "DESCONOCIDO",
                "ACTIVO"
        };

        for (String estado : estados) {
            assertTrue(
                    ValidadorFilaCsv.normalizarEstado(estado)
                            .isEmpty(),
                    "Debe rechazar: " + estado
            );
        }
    }

    @Test
    void debeRechazarTildesEspaciosInternosYSimbolos() {
        String[] estados = {
                "PENDIÉNTE",
                "ENTREGÁDO",
                "EN TREGADO",
                "PENDI ENTE",
                "ENTREGADO_EXTRA",
                "ENTREGADO-1",
                "\"ENTREGADO\"",
                "PENDIENTE."
        };

        for (String estado : estados) {
            assertTrue(
                    ValidadorFilaCsv.normalizarEstado(estado)
                            .isEmpty(),
                    "Formato no admitido"
            );
        }
    }

    @Test
    void debeRechazarCaracteresUnicodeAlterados() {
        String[] estados = {
                "\uFF25NTREGADO",
                "\uFF30ENDIENTE",
                "PEND\u0131ENTE",
                "ENTREGAD\u041E",
                "PENDIENTE\u200B",
                "\u00A0ENTREGADO",
                "\u2003PENDIENTE"
        };

        for (String estado : estados) {
            assertTrue(
                    ValidadorFilaCsv.normalizarEstado(estado)
                            .isEmpty(),
                    "No debe aceptar caracteres Unicode alterados"
            );
        }
    }

    @Test
    void debeAceptarEstadoSinEvaluarCoherenciaTodavia() {
        String[] filas = {
                "ENV-0001,2026-10-01,0,ENTREGADO",
                "ENV-0002,2026-10-01,500,PENDIENTE",
                "ENV-0003,2026-10-01,1,entregado",
                "ENV-0004,2026-10-01,0, pendiente "
        };

        for (String texto : filas) {
            assertTrue(
                    ValidadorFilaCsv.detectarErrorHastaEstado(
                            Fuente.A,
                            linea(2, texto)
                    ).isEmpty(),
                    "La coherencia aun no debe comprobarse: "
                            + texto
            );
        }
    }

    @Test
    void debeCrearErrorEstadoConFuenteLineaYTextoOriginal() {
        String texto =
                "ENV-0001,2026-10-01,2,DESCONOCIDO";

        RegistroOperativo registro =
                ValidadorFilaCsv.detectarErrorHastaEstado(
                        Fuente.B,
                        linea(18, texto)
                ).orElseThrow();

        assertEquals(Fuente.B, registro.fuente());
        assertEquals(18, registro.numeroLinea());
        assertFalse(registro.valido());

        assertEquals(
                CodigoErrorFila.ESTADO_INVALIDO,
                registro.codigoError()
        );

        assertEquals(texto, registro.textoOriginal());

        assertNull(registro.referenciaEnvio());
        assertNull(registro.fechaRegistro());
        assertNull(registro.unidades());
        assertNull(registro.estado());
    }

    @Test
    void debeRespetarPrioridadDeLosSeisErrores() {
        String[] filas = {
                "x".repeat(513) + ",2026-02-30,501,INVALIDO",
                "NO-0001,2026-02-30,501",
                "NO-0001,2026-02-30,501,INVALIDO",
                "ENV-0001,2026-02-30,501,INVALIDO",
                "ENV-0001,2026-10-01,501,INVALIDO",
                "ENV-0001,2026-10-01,1,INVALIDO"
        };

        CodigoErrorFila[] erroresEsperados = {
                CodigoErrorFila.LONGITUD_LINEA,
                CodigoErrorFila.NUMERO_COLUMNAS,
                CodigoErrorFila.REFERENCIA_INVALIDA,
                CodigoErrorFila.FECHA_INVALIDA,
                CodigoErrorFila.UNIDADES_INVALIDAS,
                CodigoErrorFila.ESTADO_INVALIDO
        };

        for (int i = 0; i < filas.length; i++) {
            RegistroOperativo registro =
                    ValidadorFilaCsv.detectarErrorHastaEstado(
                            Fuente.A,
                            linea(i + 2, filas[i])
                    ).orElseThrow();

            assertEquals(
                    erroresEsperados[i],
                    registro.codigoError(),
                    "Prioridad incorrecta en caso " + (i + 1)
            );

            assertEquals(i + 2, registro.numeroLinea());
            assertFalse(registro.valido());
        }
    }

    @Test
    void debeRechazarCampoEstadoVacioYComillasLiterales() {
        String[] filas = {
                "ENV-0001,2026-10-01,2,",
                "ENV-0001,2026-10-01,2,   ",
                "ENV-0001,2026-10-01,2,\"ENTREGADO\"",
                "ENV-0001,2026-10-01,2,\"PENDIENTE\""
        };

        for (String texto : filas) {
            RegistroOperativo registro =
                    ValidadorFilaCsv.detectarErrorHastaEstado(
                            Fuente.B,
                            linea(6, texto)
                    ).orElseThrow();

            assertEquals(
                    CodigoErrorFila.ESTADO_INVALIDO,
                    registro.codigoError()
            );

            assertEquals(texto, registro.textoOriginal());
            assertEquals(6, registro.numeroLinea());
        }
    }

    @Test
    void debeRechazarArgumentosNulosEnSextaPrioridad() {
        LectorEstructuralCsv.LineaCsv fila =
                linea(
                        2,
                        "ENV-0001,2026-10-01,2,ENTREGADO"
                );

        assertThrows(
                NullPointerException.class,
                () -> ValidadorFilaCsv.detectarErrorHastaEstado(
                        null,
                        fila
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> ValidadorFilaCsv.detectarErrorHastaEstado(
                        Fuente.A,
                        null
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> ValidadorFilaCsv.detectarErrorHastaEstado(
                        Fuente.A,
                        linea(2, null)
                )
        );
    }


    @Test
    void debeCrearRegistroValidoEntregadoConUnidadesLimite() {
        String textoMinimo =
                "ENV-0001,2026-10-01,1,ENTREGADO";

        RegistroOperativo minimo = ValidadorFilaCsv.validar(
                Fuente.A,
                linea(2, textoMinimo)
        );

        assertTrue(minimo.valido());
        assertNull(minimo.codigoError());
        assertEquals(Fuente.A, minimo.fuente());
        assertEquals(2, minimo.numeroLinea());
        assertEquals(textoMinimo, minimo.textoOriginal());
        assertEquals("ENV-0001", minimo.referenciaEnvio());
        assertEquals(LocalDate.of(2026, 10, 1), minimo.fechaRegistro());
        assertEquals(Integer.valueOf(1), minimo.unidades());
        assertEquals(EstadoEntrega.ENTREGADO, minimo.estado());

        RegistroOperativo maximo = ValidadorFilaCsv.validar(
                Fuente.A,
                linea(3, "ENV-0002,2026-10-01,500,ENTREGADO")
        );

        assertTrue(maximo.valido());
        assertNull(maximo.codigoError());
        assertEquals(Integer.valueOf(500), maximo.unidades());
        assertEquals(EstadoEntrega.ENTREGADO, maximo.estado());
    }

    @Test
    void debeCrearRegistroValidoPendienteConCero() {
        String texto =
                "ENV-0003,2026-10-02,0,PENDIENTE";

        RegistroOperativo registro = ValidadorFilaCsv.validar(
                Fuente.B,
                linea(20, texto)
        );

        assertTrue(registro.valido());
        assertNull(registro.codigoError());
        assertEquals(Fuente.B, registro.fuente());
        assertEquals(20, registro.numeroLinea());
        assertEquals(texto, registro.textoOriginal());
        assertEquals("ENV-0003", registro.referenciaEnvio());
        assertEquals(LocalDate.of(2026, 10, 2), registro.fechaRegistro());
        assertEquals(Integer.valueOf(0), registro.unidades());
        assertEquals(EstadoEntrega.PENDIENTE, registro.estado());
    }

    @Test
    void debeNormalizarCuatroCamposYConservarTextoOriginal() {
        String texto =
                "  env-1234  , 2024-02-29 , 25 , EnTrEgAdO ";

        RegistroOperativo registro = ValidadorFilaCsv.validar(
                Fuente.B,
                linea(17, texto)
        );

        assertTrue(registro.valido());
        assertNull(registro.codigoError());

        assertEquals(Fuente.B, registro.fuente());
        assertEquals(17, registro.numeroLinea());
        assertEquals(texto, registro.textoOriginal());

        assertEquals("ENV-1234", registro.referenciaEnvio());
        assertEquals(LocalDate.of(2024, 2, 29), registro.fechaRegistro());
        assertEquals(Integer.valueOf(25), registro.unidades());
        assertEquals(EstadoEntrega.ENTREGADO, registro.estado());
    }

    @Test
    void debeMarcarEntregadoConCeroComoIncoherente() {
        String texto =
                "ENV-0001,2026-10-01,0,ENTREGADO";

        RegistroOperativo registro = ValidadorFilaCsv.validar(
                Fuente.A,
                linea(8, texto)
        );

        assertFalse(registro.valido());

        assertEquals(
                CodigoErrorFila.COHERENCIA_ESTADO_UNIDADES,
                registro.codigoError()
        );

        assertEquals(Fuente.A, registro.fuente());
        assertEquals(8, registro.numeroLinea());
        assertEquals(texto, registro.textoOriginal());

        assertNull(registro.referenciaEnvio());
        assertNull(registro.fechaRegistro());
        assertNull(registro.unidades());
        assertNull(registro.estado());
    }

    @Test
    void debeMarcarPendienteConUnoYQuinientosComoIncoherente() {
        String[] valores = {"1", "500"};

        for (String valor : valores) {
            String texto =
                    "ENV-0002,2026-10-01,"
                    + valor
                    + ",PENDIENTE";

            RegistroOperativo registro = ValidadorFilaCsv.validar(
                    Fuente.B,
                    linea(12, texto)
            );

            assertFalse(registro.valido());

            assertEquals(
                    CodigoErrorFila.COHERENCIA_ESTADO_UNIDADES,
                    registro.codigoError()
            );

            assertEquals(Fuente.B, registro.fuente());
            assertEquals(12, registro.numeroLinea());
            assertEquals(texto, registro.textoOriginal());

            assertNull(registro.referenciaEnvio());
            assertNull(registro.fechaRegistro());
            assertNull(registro.unidades());
            assertNull(registro.estado());
        }
    }

    @Test
    void debeRespetarPrioridadDeLosSieteErrores() {
        String[] filas = {
                "x".repeat(513) + ",2026-02-30,501,INVALIDO",
                "NO-0001,2026-02-30,501",
                "NO-0001,2026-02-30,501,INVALIDO",
                "ENV-0001,2026-02-30,501,INVALIDO",
                "ENV-0001,2026-10-01,501,INVALIDO",
                "ENV-0001,2026-10-01,1,INVALIDO",
                "ENV-0001,2026-10-01,0,ENTREGADO"
        };

        CodigoErrorFila[] esperados = {
                CodigoErrorFila.LONGITUD_LINEA,
                CodigoErrorFila.NUMERO_COLUMNAS,
                CodigoErrorFila.REFERENCIA_INVALIDA,
                CodigoErrorFila.FECHA_INVALIDA,
                CodigoErrorFila.UNIDADES_INVALIDAS,
                CodigoErrorFila.ESTADO_INVALIDO,
                CodigoErrorFila.COHERENCIA_ESTADO_UNIDADES
        };

        for (int i = 0; i < filas.length; i++) {
            RegistroOperativo registro = ValidadorFilaCsv.validar(
                    Fuente.A,
                    linea(i + 2, filas[i])
            );

            assertFalse(registro.valido());

            assertEquals(
                    esperados[i],
                    registro.codigoError(),
                    "Prioridad incorrecta en el caso " + (i + 1)
            );

            assertEquals(i + 2, registro.numeroLinea());

            if (i == 0) {
                assertNull(registro.textoOriginal());
            } else {
                assertEquals(filas[i], registro.textoOriginal());
            }
        }
    }

    @Test
    void debeClasificarLineaVaciaComoNumeroColumnasEnValidacionFinal() {
        RegistroOperativo registro = ValidadorFilaCsv.validar(
                Fuente.B,
                linea(6, "")
        );

        assertFalse(registro.valido());

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                registro.codigoError()
        );

        assertEquals(Fuente.B, registro.fuente());
        assertEquals(6, registro.numeroLinea());

        // El modelo representa una linea vacia mediante null.
        assertNull(registro.textoOriginal());

        assertNull(registro.referenciaEnvio());
        assertNull(registro.fechaRegistro());
        assertNull(registro.unidades());
        assertNull(registro.estado());
    }

    @Test
    void debeRespetarLimite512AntesDeNormalizar() {
        String base =
                "ENV-0001,2026-10-01,1,ENTREGADO";

        String texto512 =
                " ".repeat(512 - base.length()) + base;

        assertEquals(
                512,
                texto512.codePointCount(0, texto512.length())
        );

        RegistroOperativo valido = ValidadorFilaCsv.validar(
                Fuente.A,
                linea(2, texto512)
        );

        assertTrue(valido.valido());
        assertEquals(texto512, valido.textoOriginal());
        assertEquals("ENV-0001", valido.referenciaEnvio());
        assertNull(valido.codigoError());

        String texto513 = " " + texto512;

        RegistroOperativo invalido = ValidadorFilaCsv.validar(
                Fuente.A,
                linea(3, texto513)
        );

        assertFalse(invalido.valido());

        assertEquals(
                CodigoErrorFila.LONGITUD_LINEA,
                invalido.codigoError()
        );

        assertNull(invalido.textoOriginal());
    }

    @Test
    void debePriorizarUnidadesInvalidasSobreCoherencia() {
        String[] filas = {
                "ENV-0001,2026-10-01,001,PENDIENTE",
                "ENV-0002,2026-10-01,501,PENDIENTE",
                "ENV-0003,2026-10-01,-1,ENTREGADO"
        };

        for (String texto : filas) {
            RegistroOperativo registro = ValidadorFilaCsv.validar(
                    Fuente.A,
                    linea(10, texto)
            );

            assertFalse(registro.valido());

            assertEquals(
                    CodigoErrorFila.UNIDADES_INVALIDAS,
                    registro.codigoError()
            );

            assertEquals(texto, registro.textoOriginal());
        }
    }

    @Test
    void debeRechazarArgumentosNulosEnValidar() {
        LectorEstructuralCsv.LineaCsv fila =
                linea(
                        2,
                        "ENV-0001,2026-10-01,1,ENTREGADO"
                );

        assertThrows(
                NullPointerException.class,
                () -> ValidadorFilaCsv.validar(null, fila)
        );

        assertThrows(
                NullPointerException.class,
                () -> ValidadorFilaCsv.validar(Fuente.A, null)
        );

        assertThrows(
                NullPointerException.class,
                () -> ValidadorFilaCsv.validar(
                        Fuente.A,
                        linea(2, null)
                )
        );
    }


    @Test
    void debeValidarEntradaConBomCrLfYNormalizacion() {
        String contenido = "\uFEFF"
                + ENCABEZADO_INTEGRACION
                + "\r\n"
                + "  env-1234  , 2024-02-29 , 25 , EnTrEgAdO "
                + "\r\n"
                + "ENV-5678,2026-10-01,0,PENDIENTE"
                + "\r\n";

        EntradaCsv entrada = prepararEntradaIntegrada(
                Fuente.A,
                "C:\\reportes\\entrada.CSV",
                contenido
        );

        List<RegistroOperativo> registros =
                ValidadorFilaCsv.validarEntrada(entrada);

        assertEquals("entrada.CSV", entrada.nombreArchivo());
        assertEquals(2, registros.size());

        RegistroOperativo primero = registros.get(0);

        assertTrue(primero.valido());
        assertEquals(Fuente.A, primero.fuente());
        assertEquals(2, primero.numeroLinea());
        assertEquals("ENV-1234", primero.referenciaEnvio());
        assertEquals(
                LocalDate.of(2024, 2, 29),
                primero.fechaRegistro()
        );
        assertEquals(Integer.valueOf(25), primero.unidades());
        assertEquals(EstadoEntrega.ENTREGADO, primero.estado());
        assertNull(primero.codigoError());

        RegistroOperativo segundo = registros.get(1);

        assertTrue(segundo.valido());
        assertEquals(Fuente.A, segundo.fuente());
        assertEquals(3, segundo.numeroLinea());
        assertEquals("ENV-5678", segundo.referenciaEnvio());
        assertEquals(Integer.valueOf(0), segundo.unidades());
        assertEquals(EstadoEntrega.PENDIENTE, segundo.estado());
    }

    @Test
    void debeAplicarSietePrioridadesEnEntradaCompleta() {
        String[] filas = {
                "x".repeat(513) + ",2026-02-30,501,INVALIDO",
                "NO-0001,2026-02-30,501",
                "NO-0001,2026-02-30,501,INVALIDO",
                "ENV-0001,2026-02-30,501,INVALIDO",
                "ENV-0001,2026-10-01,501,INVALIDO",
                "ENV-0001,2026-10-01,1,INVALIDO",
                "ENV-0001,2026-10-01,0,ENTREGADO"
        };

        CodigoErrorFila[] esperados = {
                CodigoErrorFila.LONGITUD_LINEA,
                CodigoErrorFila.NUMERO_COLUMNAS,
                CodigoErrorFila.REFERENCIA_INVALIDA,
                CodigoErrorFila.FECHA_INVALIDA,
                CodigoErrorFila.UNIDADES_INVALIDAS,
                CodigoErrorFila.ESTADO_INVALIDO,
                CodigoErrorFila.COHERENCIA_ESTADO_UNIDADES
        };

        StringBuilder contenido =
                new StringBuilder(ENCABEZADO_INTEGRACION);

        for (String fila : filas) {
            contenido.append('\n').append(fila);
        }

        contenido.append('\n')
                .append("ENV-0009,2026-10-01,1,ENTREGADO");

        EntradaCsv entrada = prepararEntradaIntegrada(
                Fuente.A,
                "prioridades.csv",
                contenido.toString()
        );

        List<RegistroOperativo> registros =
                ValidadorFilaCsv.validarEntrada(entrada);

        assertEquals(8, registros.size());

        for (int i = 0; i < esperados.length; i++) {
            RegistroOperativo registro = registros.get(i);

            assertFalse(registro.valido());
            assertEquals(Fuente.A, registro.fuente());
            assertEquals(i + 2, registro.numeroLinea());

            assertEquals(
                    esperados[i],
                    registro.codigoError(),
                    "Prioridad incorrecta en fila " + (i + 2)
            );

            if (i == 0) {
                assertNull(registro.textoOriginal());
            } else {
                assertEquals(
                        filas[i],
                        registro.textoOriginal()
                );
            }
        }

        RegistroOperativo ultimo = registros.get(7);

        assertTrue(ultimo.valido());
        assertNull(ultimo.codigoError());
        assertEquals(9, ultimo.numeroLinea());
        assertEquals("ENV-0009", ultimo.referenciaEnvio());
    }

    @Test
    void debeContinuarDespuesDeFilasInvalidasYVacias() {
        String contenido = ENCABEZADO_INTEGRACION
                + "\n\n"
                + "ENV-0001,2026-10-01,1,ENTREGADO\r\n"
                + "ENV-0002,,0,PENDIENTE\n"
                + "ENV-0003,2026-10-01,0,PENDIENTE\n";

        EntradaCsv entrada = prepararEntradaIntegrada(
                Fuente.B,
                "mixto.csv",
                contenido
        );

        List<RegistroOperativo> registros =
                ValidadorFilaCsv.validarEntrada(entrada);

        assertEquals(4, registros.size());

        assertEquals(2, registros.get(0).numeroLinea());
        assertFalse(registros.get(0).valido());
        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                registros.get(0).codigoError()
        );
        assertNull(registros.get(0).textoOriginal());

        assertEquals(3, registros.get(1).numeroLinea());
        assertTrue(registros.get(1).valido());

        assertEquals(4, registros.get(2).numeroLinea());
        assertFalse(registros.get(2).valido());
        assertEquals(
                CodigoErrorFila.FECHA_INVALIDA,
                registros.get(2).codigoError()
        );

        assertEquals(5, registros.get(3).numeroLinea());
        assertTrue(registros.get(3).valido());

        for (RegistroOperativo registro : registros) {
            assertEquals(Fuente.B, registro.fuente());
        }
    }

    @Test
    void debeRespetarLimiteUnicodeEnEntradaCompleta() {
        String simbolo = "\uD83D\uDE80";

        String linea512 = simbolo.repeat(512);
        String linea513 = simbolo.repeat(513);

        assertEquals(
                512,
                linea512.codePointCount(0, linea512.length())
        );

        assertEquals(
                513,
                linea513.codePointCount(0, linea513.length())
        );

        EntradaCsv entrada = prepararEntradaIntegrada(
                Fuente.A,
                "unicode.csv",
                ENCABEZADO_INTEGRACION
                        + "\n" + linea512
                        + "\n" + linea513
        );

        List<RegistroOperativo> registros =
                ValidadorFilaCsv.validarEntrada(entrada);

        assertEquals(2, registros.size());

        RegistroOperativo primero = registros.get(0);

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                primero.codigoError()
        );
        assertEquals(linea512, primero.textoOriginal());
        assertEquals(2, primero.numeroLinea());

        RegistroOperativo segundo = registros.get(1);

        assertEquals(
                CodigoErrorFila.LONGITUD_LINEA,
                segundo.codigoError()
        );
        assertNull(segundo.textoOriginal());
        assertEquals(3, segundo.numeroLinea());
    }

    @Test
    void debeValidarMilFilasPreservandoOrden() {
        StringBuilder contenido =
                new StringBuilder(ENCABEZADO_INTEGRACION);

        for (int i = 0; i < 1_000; i++) {
            contenido.append("\r\n");

            if (i == 499) {
                // Fila vacia: debe conservarse.
                continue;
            }

            if (i == 750) {
                // Error local de longitud.
                contenido.append("x".repeat(513));
                continue;
            }

            contenido.append(
                    "ENV-0001,2026-10-01,0,PENDIENTE"
            );
        }

        contenido.append("\r\n");

        EntradaCsv entrada = prepararEntradaIntegrada(
                Fuente.A,
                "mil-filas.csv",
                contenido.toString()
        );

        List<RegistroOperativo> registros =
                ValidadorFilaCsv.validarEntrada(entrada);

        assertEquals(1_000, entrada.filas().size());
        assertEquals(1_000, registros.size());

        for (int i = 0; i < registros.size(); i++) {
            assertEquals(
                    i + 2,
                    registros.get(i).numeroLinea()
            );
            assertEquals(Fuente.A, registros.get(i).fuente());
        }

        assertEquals(
                CodigoErrorFila.NUMERO_COLUMNAS,
                registros.get(499).codigoError()
        );
        assertNull(registros.get(499).textoOriginal());

        assertEquals(
                CodigoErrorFila.LONGITUD_LINEA,
                registros.get(750).codigoError()
        );
        assertNull(registros.get(750).textoOriginal());

        long validos = registros.stream()
                .filter(RegistroOperativo::valido)
                .count();

        assertEquals(998L, validos);

        assertTrue(registros.get(0).valido());
        assertTrue(registros.get(999).valido());
        assertEquals(1_001, registros.get(999).numeroLinea());
    }

    @Test
    void debeMantenerFuentesIndependientesEnEntradas() {
        String contenido = ENCABEZADO_INTEGRACION
                + "\nENV-0001,2026-10-01,1,ENTREGADO\n";

        EntradaCsv entradaA = prepararEntradaIntegrada(
                Fuente.A,
                "mismo.csv",
                contenido
        );

        EntradaCsv entradaB = prepararEntradaIntegrada(
                Fuente.B,
                "mismo.csv",
                contenido
        );

        List<RegistroOperativo> registrosA =
                ValidadorFilaCsv.validarEntrada(entradaA);

        List<RegistroOperativo> registrosB =
                ValidadorFilaCsv.validarEntrada(entradaB);

        assertEquals(1, registrosA.size());
        assertEquals(1, registrosB.size());

        assertEquals(Fuente.A, registrosA.get(0).fuente());
        assertEquals(Fuente.B, registrosB.get(0).fuente());

        assertTrue(registrosA.get(0).valido());
        assertTrue(registrosB.get(0).valido());

        assertEquals(
                registrosA.get(0).referenciaEnvio(),
                registrosB.get(0).referenciaEnvio()
        );

        assertEquals(2, registrosA.get(0).numeroLinea());
        assertEquals(2, registrosB.get(0).numeroLinea());
    }

    @Test
    void debeDevolverListaInmutableDeRegistros() {
        EntradaCsv entrada = prepararEntradaIntegrada(
                Fuente.A,
                "inmutable.csv",
                ENCABEZADO_INTEGRACION
                        + "\nENV-0001,2026-10-01,1,ENTREGADO"
        );

        List<RegistroOperativo> registros =
                ValidadorFilaCsv.validarEntrada(entrada);

        assertEquals(1, registros.size());

        assertThrows(
                UnsupportedOperationException.class,
                () -> registros.add(registros.get(0))
        );
    }

    @Test
    void debeRechazarEntradaNulaEnValidacionCompleta() {
        assertThrows(
                NullPointerException.class,
                () -> ValidadorFilaCsv.validarEntrada(null)
        );
    }
}
