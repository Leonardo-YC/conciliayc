package com.conciliayc.domain.csv;

import com.conciliayc.domain.model.Fuente;
import org.junit.jupiter.api.Test;

import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class EntradaCsvTest {

    private static final String CABECERA =
            "referencia_envio,fecha_registro,unidades,estado";

    private static byte[] bytes(String texto) {
        return texto.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] csvValido() {
        return bytes(
                CABECERA
                + "\nENV-0001,2026-10-01,2,ENTREGADO\n"
        );
    }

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
    void debeAsociarFuenteAYConservarFilasSinValidarlas() {
        String filaMalformada = "uno,dos";
        String filaLarga = "x".repeat(513);

        EntradaCsv entrada = EntradaCsv.preparar(
                Fuente.A,
                "interno.csv",
                bytes(
                        CABECERA + "\n"
                        + filaMalformada + "\n"
                        + filaLarga + "\n\n"
                )
        );

        assertEquals(Fuente.A, entrada.fuente());
        assertEquals("interno.csv", entrada.nombreArchivo());
        assertEquals(3, entrada.filas().size());

        assertEquals(
                filaMalformada,
                entrada.filas().get(0).textoOriginal()
        );

        assertEquals(
                filaLarga,
                entrada.filas().get(1).textoOriginal()
        );

        assertEquals(
                "",
                entrada.filas().get(2).textoOriginal()
        );

        assertEquals(
                4,
                entrada.filas().get(2).numeroLinea()
        );
    }

    @Test
    void debePermitirFuentesAyBConElMismoContenido() {
        byte[] contenido = csvValido();

        EntradaCsv entradaA = EntradaCsv.preparar(
                Fuente.A,
                "reporte.csv",
                contenido
        );

        EntradaCsv entradaB = EntradaCsv.preparar(
                Fuente.B,
                "reporte.csv",
                contenido
        );

        assertEquals(Fuente.A, entradaA.fuente());
        assertEquals(Fuente.B, entradaB.fuente());

        assertEquals(
                entradaA.filas(),
                entradaB.filas()
        );
    }

    @Test
    void debeConservarSoloNombreBaseDeRutas() {
        EntradaCsv windows = EntradaCsv.preparar(
                Fuente.A,
                "C:\\privado\\operaciones\\informe.csv",
                csvValido()
        );

        EntradaCsv unix = EntradaCsv.preparar(
                Fuente.B,
                "/home/usuario/datos/informe.csv",
                csvValido()
        );

        assertEquals("informe.csv", windows.nombreArchivo());
        assertEquals("informe.csv", unix.nombreArchivo());
    }

    @Test
    void debeSanearControlesYConservarUnicode() {
        EntradaCsv entrada = EntradaCsv.preparar(
                Fuente.A,
                "  Reporte ágil \uD83D\uDE80\u0007.csv \t",
                csvValido()
        );

        assertEquals(
                "Reporte ágil \uD83D\uDE80.csv",
                entrada.nombreArchivo()
        );
    }

    @Test
    void debeAceptarExtensionCsvEnMayusculas() {
        EntradaCsv entrada = EntradaCsv.preparar(
                Fuente.B,
                "REPORTE.CSV",
                csvValido()
        );

        assertEquals("REPORTE.CSV", entrada.nombreArchivo());
    }

    @Test
    void debeRechazarNombresNulosOVacios() {
        String[] nombresInvalidos = {
                null,
                "",
                "   ",
                "C:\\carpeta\\",
                "/home/usuario/"
        };

        for (String nombre : nombresInvalidos) {
            IllegalArgumentException error = assertThrows(
                    IllegalArgumentException.class,
                    () -> EntradaCsv.preparar(
                            Fuente.A,
                            nombre,
                            csvValido()
                    )
            );

            assertMotivoGlobal(
                    error,
                    nombre == null
                            ? ExcepcionGlobalCsv.Motivo.NOMBRE_AUSENTE
                            : ExcepcionGlobalCsv.Motivo.NOMBRE_INVALIDO
            );
        }
    }

    @Test
    void debeRechazarExtensionesIncorrectas() {
        String[] nombresInvalidos = {
                "informe.txt",
                "informe",
                "informe.csv.exe",
                "informe.csv.txt"
        };

        for (String nombre : nombresInvalidos) {
            IllegalArgumentException error = assertThrows(
                    IllegalArgumentException.class,
                    () -> EntradaCsv.preparar(
                            Fuente.A,
                            nombre,
                            csvValido()
                    )
            );

            assertMotivoGlobal(
                    error,
                    ExcepcionGlobalCsv.Motivo.EXTENSION_INVALIDA
            );
        }
    }

    @Test
    void debeRespetarLimiteDe128CaracteresUnicode() {
        String simbolo = "\uD83D\uDE80";

        String nombre128 = simbolo.repeat(124) + ".csv";
        String nombre129 = simbolo.repeat(125) + ".csv";

        EntradaCsv entrada = EntradaCsv.preparar(
                Fuente.A,
                nombre128,
                csvValido()
        );

        assertEquals(nombre128, entrada.nombreArchivo());

        assertEquals(
                128,
                entrada.nombreArchivo().codePointCount(
                        0,
                        entrada.nombreArchivo().length()
                )
        );

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> EntradaCsv.preparar(
                        Fuente.A,
                        nombre129,
                        csvValido()
                )
        );

        assertMotivoGlobal(
                error,
                ExcepcionGlobalCsv.Motivo.NOMBRE_INVALIDO
        );
    }

    @Test
    void debeRechazarFuenteOContenidoAusente() {
        assertThrows(
                NullPointerException.class,
                () -> EntradaCsv.preparar(
                        null,
                        "informe.csv",
                        csvValido()
                )
        );

        IllegalArgumentException errorContenido = assertThrows(
                IllegalArgumentException.class,
                () -> EntradaCsv.preparar(
                        Fuente.A,
                        "informe.csv",
                        null
                )
        );

        assertFalse(
                errorContenido instanceof ExcepcionGlobalCsv
        );
    }

    @Test
    void debePropagarErroresGlobalesDelCsv() {
        byte[] utf8Invalido = {
                (byte) 0xC3,
                (byte) 0x28
        };

        IllegalArgumentException errorUtf8 = assertThrows(
                IllegalArgumentException.class,
                () -> EntradaCsv.preparar(
                        Fuente.A,
                        "informe.csv",
                        utf8Invalido
                )
        );

        assertMotivoGlobal(
                errorUtf8,
                ExcepcionGlobalCsv.Motivo.UTF8_INVALIDO
        );

        IllegalArgumentException errorEncabezado = assertThrows(
                IllegalArgumentException.class,
                () -> EntradaCsv.preparar(
                        Fuente.A,
                        "informe.csv",
                        bytes("cabecera_incorrecta\nfila")
                )
        );

        assertMotivoGlobal(
                errorEncabezado,
                ExcepcionGlobalCsv.Motivo.ENCABEZADO_INVALIDO
        );

        IllegalArgumentException errorSinFilas = assertThrows(
                IllegalArgumentException.class,
                () -> EntradaCsv.preparar(
                        Fuente.A,
                        "informe.csv",
                        bytes(CABECERA + "\n")
                )
        );

        assertMotivoGlobal(
                errorSinFilas,
                ExcepcionGlobalCsv.Motivo.SIN_FILAS_DATOS
        );

        IllegalArgumentException errorArchivoVacio = assertThrows(
                IllegalArgumentException.class,
                () -> EntradaCsv.preparar(
                        Fuente.A,
                        "informe.csv",
                        new byte[0]
                )
        );

        assertMotivoGlobal(
                errorArchivoVacio,
                ExcepcionGlobalCsv.Motivo.ARCHIVO_VACIO
        );
    }

    @Test
    void debeIntegrarBomCrLfYFilasVacias() {
        String primera = "ENV-0001,2026-10-01,2,ENTREGADO";
        String tercera = " env-0002 ,2026-10-02,0,PENDIENTE ";

        String texto = CABECERA
                + "\r\n" + primera
                + "\r\n"
                + "\r\n" + tercera
                + "\n";

        byte[] sinBom = bytes(texto);
        byte[] conBom = new byte[sinBom.length + 3];

        conBom[0] = (byte) 0xEF;
        conBom[1] = (byte) 0xBB;
        conBom[2] = (byte) 0xBF;

        System.arraycopy(
                sinBom, 0,
                conBom, 3,
                sinBom.length
        );

        EntradaCsv entrada = EntradaCsv.preparar(
                Fuente.A,
                "interno.csv",
                conBom
        );

        assertEquals(Fuente.A, entrada.fuente());
        assertEquals(3, entrada.filas().size());

        assertEquals(2, entrada.filas().get(0).numeroLinea());
        assertEquals(primera, entrada.filas().get(0).textoOriginal());

        assertEquals(3, entrada.filas().get(1).numeroLinea());
        assertEquals("", entrada.filas().get(1).textoOriginal());

        assertEquals(4, entrada.filas().get(2).numeroLinea());
        assertEquals(tercera, entrada.filas().get(2).textoOriginal());
    }

    @Test
    void debeRechazarUtf8InvalidoNulYBomSinContenido() {
        byte[] utf8Invalido = {
                (byte) 0xC3,
                (byte) 0x28
        };

        IllegalArgumentException errorUtf8 = assertThrows(
                IllegalArgumentException.class,
                () -> EntradaCsv.preparar(
                        Fuente.A,
                        "interno.csv",
                        utf8Invalido
                )
        );

        assertEquals(
                "El archivo CSV no contiene UTF-8 valido",
                errorUtf8.getMessage()
        );

        assertMotivoGlobal(
                errorUtf8,
                ExcepcionGlobalCsv.Motivo.UTF8_INVALIDO
        );

        assertInstanceOf(
                CharacterCodingException.class,
                errorUtf8.getCause()
        );

        IllegalArgumentException errorNul = assertThrows(
                IllegalArgumentException.class,
                () -> EntradaCsv.preparar(
                        Fuente.B,
                        "operador.csv",
                        bytes(CABECERA + "\nuno\0dos")
                )
        );

        assertEquals(
                "El archivo CSV contiene un caracter NUL",
                errorNul.getMessage()
        );

        assertMotivoGlobal(
                errorNul,
                ExcepcionGlobalCsv.Motivo.CARACTER_NUL
        );

        byte[] soloBom = {
                (byte) 0xEF,
                (byte) 0xBB,
                (byte) 0xBF
        };

        IllegalArgumentException errorSoloBom = assertThrows(
                IllegalArgumentException.class,
                () -> EntradaCsv.preparar(
                        Fuente.A,
                        "interno.csv",
                        soloBom
                )
        );

        assertMotivoGlobal(
                errorSoloBom,
                ExcepcionGlobalCsv.Motivo.TEXTO_VACIO
        );
    }

    @Test
    void debeAdmitirUnMiBExactoYRechazarElExceso() {
        String prefijo = CABECERA + "\n";

        int longitudFila =
                DecodificadorCsvUtf8.MAX_BYTES
                - bytes(prefijo).length;

        String fila = "x".repeat(longitudFila);

        byte[] contenidoMaximo = bytes(prefijo + fila);

        assertEquals(
                DecodificadorCsvUtf8.MAX_BYTES,
                contenidoMaximo.length
        );

        EntradaCsv entrada = EntradaCsv.preparar(
                Fuente.A,
                "limite.csv",
                contenidoMaximo
        );

        assertEquals(1, entrada.filas().size());
        assertEquals(fila, entrada.filas().get(0).textoOriginal());

        byte[] contenidoExcedido = bytes(prefijo + fila + "x");

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> EntradaCsv.preparar(
                        Fuente.A,
                        "limite.csv",
                        contenidoExcedido
                )
        );

        assertEquals(
                "El archivo CSV supera 1 MiB",
                error.getMessage()
        );

        assertMotivoGlobal(
                error,
                ExcepcionGlobalCsv.Motivo.TAMANIO_EXCEDIDO
        );
    }

    @Test
    void debeVerificarCeroUnaMilYMilUnaFilasConLfYCrLf() {
        String[] saltos = {"\n", "\r\n"};

        for (String salto : saltos) {
            IllegalArgumentException errorSinFilas = assertThrows(
                    IllegalArgumentException.class,
                    () -> EntradaCsv.preparar(
                            Fuente.A,
                            "interno.csv",
                            bytes(CABECERA + salto)
                    )
            );

            assertMotivoGlobal(
                    errorSinFilas,
                    ExcepcionGlobalCsv.Motivo.SIN_FILAS_DATOS
            );

            EntradaCsv unaFila = EntradaCsv.preparar(
                    Fuente.A,
                    "interno.csv",
                    bytes(CABECERA + salto + "dato" + salto)
            );

            assertEquals(1, unaFila.filas().size());

            EntradaCsv milFilas = EntradaCsv.preparar(
                    Fuente.B,
                    "operador.csv",
                    bytes(
                            CABECERA + salto
                            + ("dato" + salto).repeat(1_000)
                    )
            );

            assertEquals(1_000, milFilas.filas().size());

            assertEquals(
                    1_001,
                    milFilas.filas().get(999).numeroLinea()
            );

            IllegalArgumentException error = assertThrows(
                    IllegalArgumentException.class,
                    () -> EntradaCsv.preparar(
                            Fuente.B,
                            "operador.csv",
                            bytes(
                                    CABECERA + salto
                                    + ("dato" + salto).repeat(1_001)
                            )
                    )
            );

            assertEquals(
                    "El CSV supera el maximo de 1000 filas de datos",
                    error.getMessage()
            );

            assertMotivoGlobal(
                    error,
                    ExcepcionGlobalCsv.Motivo.EXCESO_FILAS
            );
        }
    }

    @Test
    void debeRechazarEncabezadoIncorrectoYCrAislado() {
        IllegalArgumentException cabeceraIncorrecta = assertThrows(
                IllegalArgumentException.class,
                () -> EntradaCsv.preparar(
                        Fuente.A,
                        "interno.csv",
                        bytes(
                                "Referencia_envio,fecha_registro,"
                                + "unidades,estado\nfila"
                        )
                )
        );

        assertEquals(
                "Encabezado CSV incorrecto",
                cabeceraIncorrecta.getMessage()
        );

        assertMotivoGlobal(
                cabeceraIncorrecta,
                ExcepcionGlobalCsv.Motivo.ENCABEZADO_INVALIDO
        );

        IllegalArgumentException saltoIncorrecto = assertThrows(
                IllegalArgumentException.class,
                () -> EntradaCsv.preparar(
                        Fuente.A,
                        "interno.csv",
                        bytes(CABECERA + "\nuno\rdos")
                )
        );

        assertEquals(
                "Salto de linea no admitido",
                saltoIncorrecto.getMessage()
        );

        assertMotivoGlobal(
                saltoIncorrecto,
                ExcepcionGlobalCsv.Motivo.SALTO_LINEA_INVALIDO
        );
    }

    @Test
    void debeSanearNombreUnicodeDeRutaEnElLimite() {
        String simbolo = "\uD83D\uDE80";

        String nombre128 = simbolo.repeat(124) + ".CSV";

        EntradaCsv entrada = EntradaCsv.preparar(
                Fuente.A,
                "C:\\reportes\\" + nombre128 + "\u0007 ",
                csvValido()
        );

        assertEquals(nombre128, entrada.nombreArchivo());

        assertEquals(
                128,
                entrada.nombreArchivo().codePointCount(
                        0,
                        entrada.nombreArchivo().length()
                )
        );

        String nombre129 = simbolo.repeat(125) + ".CSV";

        IllegalArgumentException errorNombreLargo = assertThrows(
                IllegalArgumentException.class,
                () -> EntradaCsv.preparar(
                        Fuente.B,
                        "/home/reportes/" + nombre129,
                        csvValido()
                )
        );

        assertMotivoGlobal(
                errorNombreLargo,
                ExcepcionGlobalCsv.Motivo.NOMBRE_INVALIDO
        );

        IllegalArgumentException errorNombreVacio = assertThrows(
                IllegalArgumentException.class,
                () -> EntradaCsv.preparar(
                        Fuente.B,
                        "/home/reportes/\u0007\t",
                        csvValido()
                )
        );

        assertMotivoGlobal(
                errorNombreVacio,
                ExcepcionGlobalCsv.Motivo.NOMBRE_INVALIDO
        );
    }

}
