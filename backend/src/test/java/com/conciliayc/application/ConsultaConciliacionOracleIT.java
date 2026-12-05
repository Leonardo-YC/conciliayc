package com.conciliayc.application;

import com.conciliayc.domain.csv.LectorEstructuralCsv;
import com.conciliayc.domain.model.TipoResultado;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.conciliayc.testing.oracle.OracleIsolatedIT;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.transaction.AfterTransaction;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@OracleIsolatedIT
@TestPropertySource(properties = {
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "spring.jpa.properties.hibernate.query.fail_on_pagination_over_collection_fetch=true"
})
@Transactional
@Rollback
class ConsultaConciliacionOracleIT {

    @Autowired
    private ServicioConciliacion servicioPersistencia;

    @Autowired
    private ServicioConsultaConciliacion servicioConsulta;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private DataSource dataSource;

    private final List<Long> idsCreados = new ArrayList<>();

    private static final String CABECERA =
            LectorEstructuralCsv.ENCABEZADO;

    private static String csv(String... filas) {
        return CABECERA + "\n" + String.join("\n", filas);
    }

    private static byte[] utf8(String contenido) {
        return contenido.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] archivoA() {
        return utf8(csv(
                "ENV-0001,2026-10-01,1,ENTREGADO",
                "ENV-0002,2026-10-01,2,ENTREGADO",
                "ENV-0003,2026-10-01,1,ENTREGADO",
                "ENV-0005,2026-10-01,1,ENTREGADO",
                "ENV-0005,2026-10-02,1,ENTREGADO",
                "ENV-0009,2026-02-30,1,ENTREGADO"
        ));
    }

    private static byte[] archivoB() {
        return utf8(csv(
                "ENV-0001,2026-10-01,1,ENTREGADO",
                "ENV-0002,2026-10-01,3,ENTREGADO",
                "ENV-0004,2026-10-01,1,ENTREGADO",
                "ENV-0005,2026-10-01,1,ENTREGADO",
                "ENV-0008,2026-02-30,1,ENTREGADO"
        ));
    }

    private long crearEjecucionSintetica() {
        String etiqueta = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12);

        ResumenConciliacionPersistida resumen =
                servicioPersistencia.ejecutar(
                        "e064_" + etiqueta + "_a.csv",
                        archivoA(),
                        "e064_" + etiqueta + "_b.csv",
                        archivoB()
                );

        assertTrue(resumen.id() > 0);
        assertEquals(6, resumen.filasA());
        assertEquals(5, resumen.filasB());
        assertEquals(9L, resumen.totalResultados());

        idsCreados.add(resumen.id());

        // Ejecutar SQL pendiente antes de la lectura.
        entityManager.flush();

        // Evitar lecturas satisfechas por entidades previamente
        // administradas en el contexto JPA.
        entityManager.clear();

        return resumen.id();
    }

    private static String claveOrden(
            ResultadoConciliacionLectura resultado
    ) {
        ResultadoConciliacionLectura.RegistroLectura registro =
                resultado.a() != null
                        ? resultado.a()
                        : resultado.b();

        assertNotNull(registro);

        return String.valueOf(resultado.referenciaEnvio())
                + ":" + registro.fuente()
                + ":" + registro.numeroLinea();
    }

    @Test
    void debeRecuperarMetadatosYConteosDeOchoCategorias() {
        long id = crearEjecucionSintetica();

        DetalleConciliacionLectura detalle =
                servicioConsulta.obtenerConciliacion(id);

        assertEquals(id, detalle.id());
        assertEquals(6, detalle.filasA());
        assertEquals(5, detalle.filasB());
        assertEquals("C01-RN-1.0", detalle.versionReglas());
        assertNotNull(detalle.creadaEn());

        assertEquals(64, detalle.hashA().length());
        assertEquals(64, detalle.hashB().length());

        assertTrue(detalle.nombreA().endsWith("_a.csv"));
        assertTrue(detalle.nombreB().endsWith("_b.csv"));

        assertEquals(9L, detalle.totalResultados());
        assertEquals(
                TipoResultado.values().length,
                detalle.conteos().size()
        );

        assertEquals(
                1L,
                detalle.conteos().get(TipoResultado.COINCIDENTE)
        );

        assertEquals(
                1L,
                detalle.conteos().get(TipoResultado.DISCREPANTE)
        );

        assertEquals(
                1L,
                detalle.conteos().get(TipoResultado.SOLO_A)
        );

        assertEquals(
                1L,
                detalle.conteos().get(TipoResultado.SOLO_B)
        );

        assertEquals(
                2L,
                detalle.conteos().get(TipoResultado.AMBIGUA_A)
        );

        assertEquals(
                1L,
                detalle.conteos().get(TipoResultado.AMBIGUA_B)
        );

        assertEquals(
                1L,
                detalle.conteos().get(TipoResultado.INVALIDO_A)
        );

        assertEquals(
                1L,
                detalle.conteos().get(TipoResultado.INVALIDO_B)
        );

        // Otra ejecucion sintetica con solo una categoria.
        String etiqueta = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12);

        byte[] igual = utf8(csv(
                "ENV-0999,2026-10-01,1,ENTREGADO"
        ));

        ResumenConciliacionPersistida simple =
                servicioPersistencia.ejecutar(
                        "e064_" + etiqueta + "_a.csv",
                        igual,
                        "e064_" + etiqueta + "_b.csv",
                        igual
                );

        idsCreados.add(simple.id());

        entityManager.flush();
        entityManager.clear();

        DetalleConciliacionLectura detalleSimple =
                servicioConsulta.obtenerConciliacion(simple.id());

        assertEquals(1L, detalleSimple.totalResultados());

        for (TipoResultado tipo : TipoResultado.values()) {
            long esperado =
                    tipo == TipoResultado.COINCIDENTE ? 1L : 0L;

            assertEquals(
                    esperado,
                    detalleSimple.conteos().get(tipo),
                    "Conteo inesperado: " + tipo
            );
        }
    }

    @Test
    void debePaginarSinDuplicadosYOmisionesConOrdenEstable() {
        long id = crearEjecucionSintetica();

        List<ResultadoConciliacionLectura> recuperados =
                new ArrayList<>();

        // Nueve resultados con tamanio de pagina dos:
        // cinco paginas en total.
        for (int numeroPagina = 0; numeroPagina < 5; numeroPagina++) {

            PaginaResultadosLectura pagina =
                    servicioConsulta.consultarResultados(
                            id, null, numeroPagina, 2
                    );

            assertEquals(numeroPagina, pagina.pagina());
            assertEquals(2, pagina.tamanio());
            assertEquals(9L, pagina.totalElementos());
            assertEquals(5, pagina.totalPaginas());

            if (numeroPagina < 4) {
                assertEquals(2, pagina.items().size());
            }
            else {
                assertEquals(1, pagina.items().size());
            }

            recuperados.addAll(pagina.items());
        }

        assertEquals(9, recuperados.size());

        Set<Long> idsDistintos = new HashSet<>();

        for (ResultadoConciliacionLectura resultado : recuperados) {
            assertTrue(
                    idsDistintos.add(resultado.id()),
                    "Resultado repetido entre paginas"
            );
        }

        assertEquals(9, idsDistintos.size());

        List<String> ordenReal = recuperados.stream()
                .map(ConsultaConciliacionOracleIT::claveOrden)
                .toList();

        assertEquals(
                List.of(
                        "ENV-0001:A:2",
                        "ENV-0002:A:3",
                        "ENV-0003:A:4",
                        "ENV-0004:B:4",
                        "ENV-0005:A:5",
                        "ENV-0005:A:6",
                        "ENV-0005:B:5",
                        "null:A:7",
                        "null:B:6"
                ),
                ordenReal
        );

        // Una segunda lectura debe conservar el mismo orden.
        List<Long> segundaLectura = new ArrayList<>();

        for (int numeroPagina = 0; numeroPagina < 5; numeroPagina++) {
            PaginaResultadosLectura pagina =
                    servicioConsulta.consultarResultados(
                            id, null, numeroPagina, 2
                    );

            for (ResultadoConciliacionLectura resultado :
                    pagina.items()) {
                segundaLectura.add(resultado.id());
            }
        }

        assertEquals(
                recuperados.stream()
                        .map(ResultadoConciliacionLectura::id)
                        .toList(),
                segundaLectura
        );
    }

    @Test
    void debeFiltrarYConservarInvalidosYNulos() {
        long id = crearEjecucionSintetica();

        PaginaResultadosLectura ambiguos =
                servicioConsulta.consultarResultados(
                        id, TipoResultado.AMBIGUA_A, 0, 20
                );

        assertEquals(2L, ambiguos.totalElementos());
        assertEquals(1, ambiguos.totalPaginas());
        assertEquals(2, ambiguos.items().size());

        Set<Long> registrosDistintos = new HashSet<>();

        for (ResultadoConciliacionLectura item :
                ambiguos.items()) {

            assertEquals(TipoResultado.AMBIGUA_A, item.tipo());
            assertEquals("ENV-0005", item.referenciaEnvio());
            assertNotNull(item.a());
            assertNull(item.b());

            assertTrue(registrosDistintos.add(item.a().id()));
        }

        assertEquals(2, registrosDistintos.size());

        PaginaResultadosLectura invalidosA =
                servicioConsulta.consultarResultados(
                        id, TipoResultado.INVALIDO_A, 0, 20
                );

        assertEquals(1L, invalidosA.totalElementos());

        ResultadoConciliacionLectura invalido =
                invalidosA.items().get(0);

        assertEquals(TipoResultado.INVALIDO_A, invalido.tipo());
        assertNull(invalido.referenciaEnvio());
        assertNull(invalido.b());
        assertNotNull(invalido.a());

        assertEquals("N", invalido.a().valido());
        assertEquals(
                "FECHA_INVALIDA",
                invalido.a().codigoError()
        );

        assertNull(invalido.a().referenciaEnvio());
        assertNull(invalido.a().fechaRegistro());
        assertNull(invalido.a().unidades());
        assertNull(invalido.a().estado());

        assertEquals(
                "ENV-0009,2026-02-30,1,ENTREGADO",
                invalido.a().textoOriginal()
        );

        PaginaResultadosLectura invalidosB =
                servicioConsulta.consultarResultados(
                        id, TipoResultado.INVALIDO_B, 0, 20
                );

        assertEquals(1L, invalidosB.totalElementos());
        assertNull(invalidosB.items().get(0).a());
        assertNotNull(invalidosB.items().get(0).b());

        // Pagina fuera del rango: conciliacion existente,
        // pero sin elementos en la pagina solicitada.
        PaginaResultadosLectura fueraDeRango =
                servicioConsulta.consultarResultados(
                        id, null, 20, 2
                );

        assertTrue(fueraDeRango.items().isEmpty());
        assertEquals(9L, fueraDeRango.totalElementos());
        assertEquals(5, fueraDeRango.totalPaginas());

        // Una conciliacion inexistente es otro caso.
        long inexistente = Long.MAX_VALUE;

        assertThrows(
                NoSuchElementException.class,
                () -> servicioConsulta.obtenerConciliacion(inexistente)
        );

        assertThrows(
                NoSuchElementException.class,
                () -> servicioConsulta.consultarResultados(
                        inexistente, null, 0, 20
                )
        );

        // Se acepta el maximo permitido.
        PaginaResultadosLectura maximo =
                servicioConsulta.consultarResultados(
                        id, null, 0, 100
                );

        assertEquals(100, maximo.tamanio());
        assertEquals(9, maximo.items().size());

        // Se rechazan parametros invalidos.
        assertThrows(
                IllegalArgumentException.class,
                () -> servicioConsulta.consultarResultados(
                        id, null, -1, 20
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> servicioConsulta.consultarResultados(
                        id, null, 0, 101
                )
        );
    }

    @Test
    void debeEvitarConsultasNMasUnoAlRecuperarPagina() {
        long id = crearEjecucionSintetica();

        SessionFactory sessionFactory =
                entityManagerFactory.unwrap(SessionFactory.class);

        Statistics estadisticas =
                sessionFactory.getStatistics();

        // Medir solo las sentencias de esta operacion.
        long antes = estadisticas.getPrepareStatementCount();

        PaginaResultadosLectura pagina =
                servicioConsulta.consultarResultados(
                        id, null, 0, 2
                );

        long despues = estadisticas.getPrepareStatementCount();
        long sentencias = despues - antes;

        assertEquals(2, pagina.items().size());
        assertEquals(9L, pagina.totalElementos());
        assertEquals(5, pagina.totalPaginas());

        // Existe una consulta de comprobacion de ID,
        // una consulta paginada y una consulta de conteo.
        // La recuperacion de A/B no debe generar N consultas.
        assertTrue(
                sentencias >= 2 && sentencias <= 3,
                "Numero de sentencias inesperado: " + sentencias
        );

        for (ResultadoConciliacionLectura item :
                pagina.items()) {
            assertNotNull(item.a());
            assertNotNull(item.b());
            assertNotNull(item.a().referenciaEnvio());
            assertNotNull(item.b().referenciaEnvio());
        }
    }

    @AfterTransaction
    void comprobarQueNoQuedaronResiduos() {
        if (idsCreados.isEmpty()) {
            return;
        }

        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        for (Long id : idsCreados) {
            assertEquals(
                    0L,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM RESULTADO WHERE CONCILIACION_ID = ?",
                            Long.class,
                            id
                    )
            );

            assertEquals(
                    0L,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM REGISTRO WHERE CONCILIACION_ID = ?",
                            Long.class,
                            id
                    )
            );

            assertEquals(
                    0L,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM CONCILIACION WHERE ID = ?",
                            Long.class,
                            id
                    )
            );
        }
    }
}
