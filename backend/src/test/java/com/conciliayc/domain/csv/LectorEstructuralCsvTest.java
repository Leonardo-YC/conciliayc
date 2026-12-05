package com.conciliayc.domain.csv;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LectorEstructuralCsvTest {

    private static final String CABECERA =
            "referencia_envio,fecha_registro,unidades,estado";

    private static void assertMotivoGlobal(
            IllegalArgumentException error,
            ExcepcionGlobalCsv.Motivo motivoEsperado
    ) {
        ExcepcionGlobalCsv errorCsv = assertInstanceOf(
                ExcepcionGlobalCsv.class,
                error
        );

        assertEquals(motivoEsperado, errorCsv.motivo());
    }

    @Test
    void debeLeerLfConNumerosDeLinea() {
        String fila1 = "ENV-0001,2026-10-01,2,ENTREGADO";
        String fila2 = "ENV-0002,2026-10-02,0,PENDIENTE";

        List<LectorEstructuralCsv.LineaCsv> resultado =
                LectorEstructuralCsv.leer(
                        CABECERA + "\n" + fila1 + "\n" + fila2
                );

        assertEquals(
                List.of(
                        new LectorEstructuralCsv.LineaCsv(2, fila1),
                        new LectorEstructuralCsv.LineaCsv(3, fila2)
                ),
                resultado
        );
    }

    @Test
    void debeAceptarCrLfYMezclaConLf() {
        String resultado = CABECERA
                + "\r\nfila1"
                + "\nfila2"
                + "\r\nfila3\r\n";

        List<LectorEstructuralCsv.LineaCsv> filas =
                LectorEstructuralCsv.leer(resultado);

        assertEquals(
                List.of(
                        new LectorEstructuralCsv.LineaCsv(2, "fila1"),
                        new LectorEstructuralCsv.LineaCsv(3, "fila2"),
                        new LectorEstructuralCsv.LineaCsv(4, "fila3")
                ),
                filas
        );
    }

    @Test
    void debeConservarLineasVaciasIntermedias() {
        String texto = CABECERA + "\nuno\n\n\nultimo\n";

        List<LectorEstructuralCsv.LineaCsv> filas =
                LectorEstructuralCsv.leer(texto);

        assertEquals(4, filas.size());
        assertEquals(2, filas.get(0).numeroLinea());
        assertEquals("", filas.get(1).textoOriginal());
        assertEquals(3, filas.get(1).numeroLinea());
        assertEquals("", filas.get(2).textoOriginal());
        assertEquals(4, filas.get(2).numeroLinea());
        assertEquals("ultimo", filas.get(3).textoOriginal());
        assertEquals(5, filas.get(3).numeroLinea());
    }

    @Test
    void debeExcluirSoloLineaTerminalArtificial() {
        IllegalArgumentException sinSalto = assertThrows(
                IllegalArgumentException.class,
                () -> LectorEstructuralCsv.leer(CABECERA)
        );

        assertMotivoGlobal(
                sinSalto,
                ExcepcionGlobalCsv.Motivo.SIN_FILAS_DATOS
        );

        IllegalArgumentException conLf = assertThrows(
                IllegalArgumentException.class,
                () -> LectorEstructuralCsv.leer(CABECERA + "\n")
        );

        assertMotivoGlobal(
                conLf,
                ExcepcionGlobalCsv.Motivo.SIN_FILAS_DATOS
        );

        IllegalArgumentException conCrLf = assertThrows(
                IllegalArgumentException.class,
                () -> LectorEstructuralCsv.leer(CABECERA + "\r\n")
        );

        assertMotivoGlobal(
                conCrLf,
                ExcepcionGlobalCsv.Motivo.SIN_FILAS_DATOS
        );

        assertEquals(
                List.of(
                        new LectorEstructuralCsv.LineaCsv(2, "")
                ),
                LectorEstructuralCsv.leer(CABECERA + "\n\n")
        );
    }

    @Test
    void debeExigirEncabezadoExacto() {
        String[] incorrectos = {
                "Referencia_envio,fecha_registro,unidades,estado",
                " " + CABECERA,
                CABECERA + " ",
                CABECERA + ",extra",
                "referencia_envio,fecha_registro,unidades",
                "\uFEFF" + CABECERA
        };

        for (String cabecera : incorrectos) {
            IllegalArgumentException error = assertThrows(
                    IllegalArgumentException.class,
                    () -> LectorEstructuralCsv.leer(
                            cabecera + "\nfila"
                    )
            );

            assertMotivoGlobal(
                    error,
                    ExcepcionGlobalCsv.Motivo.ENCABEZADO_INVALIDO
            );
        }

        IllegalArgumentException errorNulo = assertThrows(
                IllegalArgumentException.class,
                () -> LectorEstructuralCsv.leer(null)
        );

        assertFalse(
                errorNulo instanceof ExcepcionGlobalCsv
        );

        IllegalArgumentException errorTextoVacio = assertThrows(
                IllegalArgumentException.class,
                () -> LectorEstructuralCsv.leer("")
        );

        assertMotivoGlobal(
                errorTextoVacio,
                ExcepcionGlobalCsv.Motivo.ENCABEZADO_INVALIDO
        );
    }

    @Test
    void debeRechazarCrAislado() {
        String[] incorrectos = {
                CABECERA + "\rfila",
                CABECERA + "\nuno\rdos",
                CABECERA + "\nuno\r"
        };

        for (String texto : incorrectos) {
            IllegalArgumentException error = assertThrows(
                    IllegalArgumentException.class,
                    () -> LectorEstructuralCsv.leer(texto)
            );

            assertMotivoGlobal(
                    error,
                    ExcepcionGlobalCsv.Motivo.SALTO_LINEA_INVALIDO
            );
        }
    }

    @Test
    void debePreservarFilasConColumnasIncorrectas() {
        List<LectorEstructuralCsv.LineaCsv> filas =
                LectorEstructuralCsv.leer(
                        CABECERA + "\nuno,dos\na,b,c,d,e"
                );

        assertEquals(2, filas.size());
        assertEquals("uno,dos", filas.get(0).textoOriginal());
        assertEquals("a,b,c,d,e", filas.get(1).textoOriginal());
    }

    @Test
    void debePreservarFilasMayoresDe512Caracteres() {
        String lineaLarga = "x".repeat(513);

        List<LectorEstructuralCsv.LineaCsv> filas =
                LectorEstructuralCsv.leer(
                        CABECERA + "\n" + lineaLarga
                );

        assertEquals(1, filas.size());
        assertEquals(lineaLarga, filas.get(0).textoOriginal());
        assertEquals(2, filas.get(0).numeroLinea());
    }

    @Test
    void debeConservarContenidoSinNormalizacion() {
        String fila1 = " env-0001 , 2026-10-01 ,02, entregado ";
        String fila2 = "\"ENV-0002\",2026-10-02,2,ENTREGADO";

        List<LectorEstructuralCsv.LineaCsv> filas =
                LectorEstructuralCsv.leer(
                        CABECERA + "\n" + fila1 + "\n" + fila2
                );

        assertEquals(fila1, filas.get(0).textoOriginal());
        assertEquals(fila2, filas.get(1).textoOriginal());
    }

    @Test
    void debeDevolverListaInmutable() {
        List<LectorEstructuralCsv.LineaCsv> filas =
                LectorEstructuralCsv.leer(CABECERA + "\nfila");

        assertThrows(
                UnsupportedOperationException.class,
                () -> filas.add(
                        new LectorEstructuralCsv.LineaCsv(3, "otra")
                )
        );
    }

    @Test
    void debeAceptarUnaFilaConLfYCrLf() {
        String fila = "ENV-0001,2026-10-01,2,ENTREGADO";

        String[] saltos = {"\n", "\r\n"};

        for (String salto : saltos) {
            String texto = CABECERA + salto + fila;

            List<LectorEstructuralCsv.LineaCsv> filas =
                    LectorEstructuralCsv.leer(texto);

            assertEquals(1, filas.size());
            assertEquals(2, filas.get(0).numeroLinea());
            assertEquals(fila, filas.get(0).textoOriginal());

            List<LectorEstructuralCsv.LineaCsv> conSaltoFinal =
                    LectorEstructuralCsv.leer(texto + salto);

            assertEquals(filas, conSaltoFinal);
        }
    }

    @Test
    void debeAceptarMilFilasConLfYCrLf() {
        String[] saltos = {"\n", "\r\n"};

        for (String salto : saltos) {
            String texto = CABECERA
                    + salto
                    + ("dato" + salto).repeat(1_000);

            List<LectorEstructuralCsv.LineaCsv> filas =
                    LectorEstructuralCsv.leer(texto);

            assertEquals(1_000, filas.size());

            assertEquals(
                    2,
                    filas.get(0).numeroLinea()
            );

            assertEquals(
                    1_001,
                    filas.get(999).numeroLinea()
            );

            assertEquals(
                    "dato",
                    filas.get(999).textoOriginal()
            );
        }
    }

    @Test
    void debeRechazarMilUnaFilasConLfYCrLf() {
        String[] saltos = {"\n", "\r\n"};

        for (String salto : saltos) {
            String texto = CABECERA
                    + salto
                    + ("dato" + salto).repeat(1_001);

            IllegalArgumentException error = assertThrows(
                    IllegalArgumentException.class,
                    () -> LectorEstructuralCsv.leer(texto),
                    "Debe rechazar 1001 filas con salto: "
                            + salto.replace("\r", "\\r")
                                   .replace("\n", "\\n")
            );

            assertMotivoGlobal(
                    error,
                    ExcepcionGlobalCsv.Motivo.EXCESO_FILAS
            );
        }
    }

    @Test
    void debeContarLineasVaciasEnElLimite() {
        String textoAceptado = CABECERA
                + "\n"
                + "dato\n".repeat(999)
                + "\n";

        List<LectorEstructuralCsv.LineaCsv> filas =
                LectorEstructuralCsv.leer(textoAceptado);

        assertEquals(1_000, filas.size());

        assertEquals(
                1_001,
                filas.get(999).numeroLinea()
        );

        assertEquals(
                "",
                filas.get(999).textoOriginal()
        );

        String textoExcedido = CABECERA
                + "\n"
                + "dato\n".repeat(999)
                + "\n\n";

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> LectorEstructuralCsv.leer(textoExcedido)
        );

        assertMotivoGlobal(
                error,
                ExcepcionGlobalCsv.Motivo.EXCESO_FILAS
        );
    }

}
