package com.conciliayc.application;

import com.conciliayc.domain.csv.LectorEstructuralCsv;
import com.conciliayc.domain.model.TipoResultado;
import com.conciliayc.persistence.repository.ResultadoJpaRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.conciliayc.testing.oracle.OracleIsolatedIT;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@OracleIsolatedIT
class PersistenciaConciliacionOracleIT {

    @Autowired
    private ServicioConciliacion servicio;

    @Autowired
    private DataSource dataSource;

    @MockitoSpyBean
    private ResultadoJpaRepository resultadoRepository;

    private static final String CABECERA =
            LectorEstructuralCsv.ENCABEZADO;

    private static String csv(String... filas) {
        return CABECERA + "\n" + String.join("\n", filas);
    }

    private static byte[] utf8(String contenido) {
        return contenido.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] archivoACompleto() {
        return utf8(csv(
                "ENV-0001,2026-10-01,1,ENTREGADO",
                "ENV-0002,2026-10-01,2,ENTREGADO",
                "ENV-0003,2026-10-01,1,ENTREGADO",
                "ENV-0005,2026-10-01,1,ENTREGADO",
                "ENV-0005,2026-10-02,1,ENTREGADO",
                "ENV-0009,2026-02-30,1,ENTREGADO"
        ));
    }

    private static byte[] archivoBCompleto() {
        return utf8(csv(
                "ENV-0001,2026-10-01,1,ENTREGADO",
                "ENV-0002,2026-10-01,3,ENTREGADO",
                "ENV-0004,2026-10-01,1,ENTREGADO",
                "ENV-0005,2026-10-01,1,ENTREGADO",
                "ENV-0008,2026-02-30,1,ENTREGADO"
        ));
    }

    private JdbcTemplate jdbc() {
        return new JdbcTemplate(dataSource);
    }

    private static String identificadorUnico() {
        return UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12);
    }

    private static long valor(Long numero) {
        assertNotNull(numero);
        return numero;
    }

    @Test
    @Transactional
    @Rollback
    void debePersistirOchoCategoriasYRelacionesCorrectas() {

        String etiqueta = identificadorUnico();

        String nombreA = "e063_" + etiqueta + "_a.csv";
        String nombreB = "e063_" + etiqueta + "_b.csv";

        byte[] contenidoA = archivoACompleto();
        byte[] contenidoB = archivoBCompleto();

        ResumenConciliacionPersistida resumen =
                servicio.ejecutar(
                        nombreA, contenidoA,
                        nombreB, contenidoB
                );

        assertTrue(resumen.id() > 0);
        assertEquals(6, resumen.filasA());
        assertEquals(5, resumen.filasB());
        assertEquals(9, resumen.totalResultados());

        for (TipoResultado tipo : TipoResultado.values()) {
            assertTrue(
                    resumen.cantidadesPorTipo().get(tipo) >= 1,
                    "Categoria ausente: " + tipo
            );
        }

        long id = resumen.id();

        JdbcTemplate consulta = jdbc();

        assertEquals(
                1L,
                valor(consulta.queryForObject(
                        "SELECT COUNT(*) FROM CONCILIACION WHERE ID = ?",
                        Long.class,
                        id
                ))
        );

        assertEquals(
                11L,
                valor(consulta.queryForObject(
                        "SELECT COUNT(*) FROM REGISTRO WHERE CONCILIACION_ID = ?",
                        Long.class,
                        id
                ))
        );

        assertEquals(
                9L,
                valor(consulta.queryForObject(
                        "SELECT COUNT(*) FROM RESULTADO WHERE CONCILIACION_ID = ?",
                        Long.class,
                        id
                ))
        );

        assertEquals(
                8L,
                valor(consulta.queryForObject(
                        """
                        SELECT COUNT(DISTINCT TIPO)
                        FROM RESULTADO
                        WHERE CONCILIACION_ID = ?
                        """,
                        Long.class,
                        id
                ))
        );

        // Dos filas distintas con la misma referencia de envio.
        assertEquals(
                2L,
                valor(consulta.queryForObject(
                        """
                        SELECT COUNT(DISTINCT ID)
                        FROM REGISTRO
                        WHERE CONCILIACION_ID = ?
                          AND FUENTE = 'A'
                          AND REFERENCIA_ENVIO = 'ENV-0005'
                        """,
                        Long.class,
                        id
                ))
        );

        // Ambos registros duplicados deben aparecer por separado.
        assertEquals(
                2L,
                valor(consulta.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM RESULTADO R
                        JOIN REGISTRO G
                          ON G.ID = R.REGISTRO_A_ID
                        WHERE R.CONCILIACION_ID = ?
                          AND R.TIPO = 'AMBIGUA_A'
                          AND G.REFERENCIA_ENVIO = 'ENV-0005'
                        """,
                        Long.class,
                        id
                ))
        );

        // Filas invalidas conservadas sin valores normalizados.
        assertEquals(
                2L,
                valor(consulta.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM REGISTRO
                        WHERE CONCILIACION_ID = ?
                          AND VALIDO = 'N'
                          AND ERROR_CODIGO = 'FECHA_INVALIDA'
                          AND REFERENCIA_ENVIO IS NULL
                          AND FECHA_REGISTRO IS NULL
                          AND UNIDADES IS NULL
                          AND ESTADO IS NULL
                        """,
                        Long.class,
                        id
                ))
        );

        // No deben existir referencias hacia otra ejecucion
        // ni registros asociados a una fuente incorrecta.
        assertEquals(
                0L,
                valor(consulta.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM RESULTADO R
                        LEFT JOIN REGISTRO A
                          ON A.ID = R.REGISTRO_A_ID
                        LEFT JOIN REGISTRO B
                          ON B.ID = R.REGISTRO_B_ID
                        WHERE R.CONCILIACION_ID = ?
                          AND (
                              (
                                  R.REGISTRO_A_ID IS NOT NULL
                                  AND (
                                      A.ID IS NULL
                                      OR A.CONCILIACION_ID <> R.CONCILIACION_ID
                                      OR A.FUENTE <> 'A'
                                  )
                              )
                              OR
                              (
                                  R.REGISTRO_B_ID IS NOT NULL
                                  AND (
                                      B.ID IS NULL
                                      OR B.CONCILIACION_ID <> R.CONCILIACION_ID
                                      OR B.FUENTE <> 'B'
                                  )
                              )
                          )
                        """,
                        Long.class,
                        id
                ))
        );

        // Cada registro participa exactamente en un resultado.
        assertEquals(
                0L,
                valor(consulta.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM REGISTRO G
                        WHERE G.CONCILIACION_ID = ?
                          AND (
                              SELECT COUNT(*)
                              FROM RESULTADO R
                              WHERE R.CONCILIACION_ID = ?
                                AND (
                                    R.REGISTRO_A_ID = G.ID
                                    OR R.REGISTRO_B_ID = G.ID
                                )
                          ) <> 1
                        """,
                        Long.class,
                        id,
                        id
                ))
        );

        assertEquals(
                MapeadorPersistencia.sha256(contenidoA),
                consulta.queryForObject(
                        "SELECT HASH_A FROM CONCILIACION WHERE ID = ?",
                        String.class,
                        id
                )
        );

        assertEquals(
                MapeadorPersistencia.sha256(contenidoB),
                consulta.queryForObject(
                        "SELECT HASH_B FROM CONCILIACION WHERE ID = ?",
                        String.class,
                        id
                )
        );

        // JUnit revierte la transaccion al finalizar.
        // Ninguna fila debe quedar confirmada.
    }

    @Test
    @Transactional
    @Rollback
    void debeGenerarIdsDistintosAlRepetirMismosArchivos() {

        String etiqueta = identificadorUnico();

        String nombreA = "e063_" + etiqueta + "_a.csv";
        String nombreB = "e063_" + etiqueta + "_b.csv";

        byte[] contenidoA = utf8(csv(
                "ENV-0200,2026-10-01,2,ENTREGADO"
        ));

        byte[] contenidoB = utf8(csv(
                "ENV-0200,2026-10-01,2,ENTREGADO"
        ));

        ResumenConciliacionPersistida primera =
                servicio.ejecutar(
                        nombreA, contenidoA,
                        nombreB, contenidoB
                );

        ResumenConciliacionPersistida segunda =
                servicio.ejecutar(
                        nombreA, contenidoA,
                        nombreB, contenidoB
                );

        assertNotEquals(primera.id(), segunda.id());
        assertEquals(1L, primera.totalResultados());
        assertEquals(1L, segunda.totalResultados());

        assertEquals(
                primera.cantidadesPorTipo(),
                segunda.cantidadesPorTipo()
        );

        assertEquals(
                1L,
                primera.cantidadesPorTipo()
                        .get(TipoResultado.COINCIDENTE)
        );

        JdbcTemplate consulta = jdbc();

        assertEquals(
                2L,
                valor(consulta.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM CONCILIACION
                        WHERE ID IN (?, ?)
                        """,
                        Long.class,
                        primera.id(),
                        segunda.id()
                ))
        );

        // Las dos ejecuciones se revierten al terminar el test.
    }

    @Test
    void debeRevertirServicioRealAnteFalloDeResultados() {

        // Este test NO tiene transaccion JUnit externa.
        // La transaccion debe proceder del servicio Spring.

        String etiqueta = identificadorUnico();

        String nombreA = "e063_rb_" + etiqueta + "_a.csv";
        String nombreB = "e063_rb_" + etiqueta + "_b.csv";

        byte[] contenidoA = utf8(csv(
                "ENV-0300,2026-10-01,1,ENTREGADO"
        ));

        byte[] contenidoB = utf8(csv(
                "ENV-0300,2026-10-01,1,ENTREGADO"
        ));

        JdbcTemplate consulta = jdbc();

        ResultadoJpaRepository spy =
                AopTestUtils.getUltimateTargetObject(
                        resultadoRepository
                );

        AtomicBoolean escriturasPreviasVerificadas =
                new AtomicBoolean(false);

        assertEquals(
                0L,
                contarConciliaciones(
                        consulta, nombreA, nombreB,
                        contenidoA, contenidoB
                )
        );

        Throwable falloPrincipal = null;

        try {
            // Se intercepta exclusivamente el guardado de
            // resultados en este contexto de prueba.
            doAnswer(invocacion -> {

                assertTrue(
                        TransactionSynchronizationManager
                                .isActualTransactionActive(),
                        "No existe transaccion Spring activa"
                );

                // Comprobar que las primeras escrituras
                // realmente llegaron a Oracle.
                assertEquals(
                        1L,
                        contarConciliaciones(
                                consulta, nombreA, nombreB,
                                contenidoA, contenidoB
                        )
                );

                assertEquals(
                        2L,
                        valor(consulta.queryForObject(
                                """
                                SELECT COUNT(*)
                                FROM REGISTRO
                                WHERE CONCILIACION_ID IN (
                                    SELECT ID
                                    FROM CONCILIACION
                                    WHERE NOMBRE_A = ?
                                      AND NOMBRE_B = ?
                                )
                                """,
                                Long.class,
                                nombreA,
                                nombreB
                        ))
                );

                escriturasPreviasVerificadas.set(true);

                throw new IllegalStateException(
                        "FALLO_E063_CONTROLADO"
                );

            }).when(spy).saveAllAndFlush(any());

            RuntimeException error = assertThrows(
                    RuntimeException.class,
                    () -> servicio.ejecutar(
                            nombreA, contenidoA,
                            nombreB, contenidoB
                    )
            );

            assertNotNull(error);
            // Solo se acepta el fallo inyectado directamente o envuelto
            // en excepciones conocidas de persistencia/transacciones.
            boolean falloControlado = false;
            Throwable causa = error;
            for (int profundidad = 0; causa != null && profundidad < 8; profundidad++) {
                if (causa.getClass() == IllegalStateException.class
                        && "FALLO_E063_CONTROLADO".equals(causa.getMessage())) {
                    falloControlado = true;
                    break;
                }
                if (!(causa instanceof org.springframework.dao.DataAccessException)
                        && !(causa instanceof org.springframework.transaction.TransactionException)
                        && !(causa instanceof jakarta.persistence.PersistenceException)) {
                    break;
                }
                Throwable siguiente = causa.getCause();
                if (siguiente == causa) {
                    break;
                }
                causa = siguiente;
            }
            assertTrue(
                    falloControlado,
                    "No se recibio FALLO_E063_CONTROLADO ni una envoltura admitida"
            );

            assertTrue(
                    escriturasPreviasVerificadas.get(),
                    "No se demostro la escritura anterior al fallo"
            );

            // Consulta independiente despues de salir
            // del metodo transaccional.
            assertEquals(
                    0L,
                    contarConciliaciones(
                            consulta, nombreA, nombreB,
                            contenidoA, contenidoB
                    ),
                    "La conciliacion debio revertirse"
            );

            assertEquals(
                    0L,
                    valor(consulta.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM REGISTRO
                            WHERE CONCILIACION_ID IN (
                                SELECT ID
                                FROM CONCILIACION
                                WHERE NOMBRE_A = ?
                                  AND NOMBRE_B = ?
                            )
                            """,
                            Long.class,
                            nombreA,
                            nombreB
                    ))
            );

            assertEquals(
                    0L,
                    valor(consulta.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM RESULTADO
                            WHERE CONCILIACION_ID IN (
                                SELECT ID
                                FROM CONCILIACION
                                WHERE NOMBRE_A = ?
                                  AND NOMBRE_B = ?
                            )
                            """,
                            Long.class,
                            nombreA,
                            nombreB
                    ))
            );
        }
        catch (RuntimeException | Error fallo) {
            falloPrincipal = fallo;
            throw fallo;
        }
        finally {
            Throwable falloReset = null;
            Throwable falloResiduos = null;
            try {
                // Retirar el comportamiento inyectado incluso ante fallos.
                reset(spy);
            }
            catch (RuntimeException | Error fallo) {
                falloReset = fallo;
            }
            try {
                // Inspeccionar los residuos aunque reset(spy) haya fallado.
                // No borrar ningun dato ni ocultar la excepcion original.
                verificarAusenciaDeResiduosDeEstaPrueba(
                        consulta,
                        nombreA,
                        nombreB,
                        contenidoA,
                        contenidoB
                );
            }
            catch (RuntimeException | Error fallo) {
                falloResiduos = fallo;
            }

            if (falloPrincipal != null) {
                if (falloReset != null && falloReset != falloPrincipal) {
                    falloPrincipal.addSuppressed(falloReset);
                }
                if (falloResiduos != null && falloResiduos != falloPrincipal) {
                    falloPrincipal.addSuppressed(falloResiduos);
                }
            }
            else if (falloReset != null) {
                if (falloResiduos != null && falloResiduos != falloReset) {
                    falloReset.addSuppressed(falloResiduos);
                }
                if (falloReset instanceof Error errorReset) {
                    throw errorReset;
                }
                throw (RuntimeException) falloReset;
            }
            else if (falloResiduos != null) {
                if (falloResiduos instanceof Error errorResiduos) {
                    throw errorResiduos;
                }
                throw (RuntimeException) falloResiduos;
            }
        }
    }

    private static long contarConciliaciones(
            JdbcTemplate consulta,
            String nombreA,
            String nombreB,
            byte[] contenidoA,
            byte[] contenidoB
    ) {
        return valor(consulta.queryForObject(
                """
                SELECT COUNT(*)
                FROM CONCILIACION
                WHERE NOMBRE_A = ?
                  AND NOMBRE_B = ?
                  AND HASH_A = ?
                  AND HASH_B = ?
                """,
                Long.class,
                nombreA,
                nombreB,
                MapeadorPersistencia.sha256(contenidoA),
                MapeadorPersistencia.sha256(contenidoB)
        ));
    }

    private static void verificarAusenciaDeResiduosDeEstaPrueba(
            JdbcTemplate consulta,
            String nombreA,
            String nombreB,
            byte[] contenidoA,
            byte[] contenidoB
    ) {
        // La consulta solo puede seleccionar ejecuciones
        // con nombres unicos y hashes de esta prueba.
        List<Long> ids = consulta.queryForList(
                """
                SELECT ID
                FROM CONCILIACION
                WHERE NOMBRE_A = ?
                  AND NOMBRE_B = ?
                  AND HASH_A = ?
                  AND HASH_B = ?
                """,
                Long.class,
                nombreA,
                nombreB,
                MapeadorPersistencia.sha256(contenidoA),
                MapeadorPersistencia.sha256(contenidoB)
        );

        if (!ids.isEmpty()) {
            throw new AssertionError(
                    "Rollback no acreditado: " + ids.size()
                            + " conciliaciones residuales; no se borraron datos"
            );
        }
    }
}
