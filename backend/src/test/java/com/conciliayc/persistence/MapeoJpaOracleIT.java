package com.conciliayc.persistence;

import com.conciliayc.persistence.entity.ConciliacionEntity;
import com.conciliayc.persistence.entity.RegistroEntity;
import com.conciliayc.persistence.entity.ResultadoEntity;

import com.conciliayc.persistence.repository.ConciliacionJpaRepository;
import com.conciliayc.persistence.repository.RegistroJpaRepository;
import com.conciliayc.persistence.repository.ResultadoJpaRepository;

import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.jpa.hibernate.ddl-auto=validate",
                "spring.jpa.generate-ddl=false",
                "spring.sql.init.mode=never"
        }
)
class MapeoJpaOracleIT {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private ConciliacionJpaRepository conciliacionRepository;

    @Autowired
    private RegistroJpaRepository registroRepository;

    @Autowired
    private ResultadoJpaRepository resultadoRepository;

    @Autowired
    private DataSource dataSource;

    @Test
    void debeValidarMappingsYConsultarTresTablas()
            throws Exception {

        assertNotNull(entityManagerFactory);
        assertNotNull(conciliacionRepository);
        assertNotNull(registroRepository);
        assertNotNull(resultadoRepository);

        var metamodelo = entityManagerFactory.getMetamodel();

        assertNotNull(
                metamodelo.entity(ConciliacionEntity.class)
        );

        assertNotNull(
                metamodelo.entity(RegistroEntity.class)
        );

        assertNotNull(
                metamodelo.entity(ResultadoEntity.class)
        );

        // Comprobar asociaciones JPA declaradas.
        assertNotNull(
                metamodelo.entity(RegistroEntity.class)
                        .getAttribute("conciliacion")
        );

        assertNotNull(
                metamodelo.entity(ResultadoEntity.class)
                        .getAttribute("conciliacion")
        );

        assertNotNull(
                metamodelo.entity(ResultadoEntity.class)
                        .getAttribute("registroA")
        );

        assertNotNull(
                metamodelo.entity(ResultadoEntity.class)
                        .getAttribute("registroB")
        );

        // Los tres count() son consultas de solo lectura.
        // No se presupone que las tablas esten vacias.
        assertTrue(conciliacionRepository.count() >= 0L);
        assertTrue(registroRepository.count() >= 0L);
        assertTrue(resultadoRepository.count() >= 0L);
    }

    @Test
    void debeConfirmarTresIdentidadesAlways()
            throws SQLException {

        String sql = """
                SELECT
                    TABLE_NAME,
                    COLUMN_NAME,
                    GENERATION_TYPE
                FROM USER_TAB_IDENTITY_COLS
                WHERE TABLE_NAME IN (
                    'CONCILIACION',
                    'REGISTRO',
                    'RESULTADO'
                )
                ORDER BY TABLE_NAME
                """;

        Set<String> tablasEncontradas = new HashSet<>();

        try (
            Connection conexion = dataSource.getConnection();
            PreparedStatement consulta =
                    conexion.prepareStatement(sql);
            ResultSet resultado = consulta.executeQuery()
        ) {
            while (resultado.next()) {

                String tabla = resultado.getString(
                        "TABLE_NAME"
                );

                String columna = resultado.getString(
                        "COLUMN_NAME"
                );

                String generacion = resultado.getString(
                        "GENERATION_TYPE"
                );

                assertEquals("ID", columna);
                assertEquals("ALWAYS", generacion);

                assertTrue(
                        tablasEncontradas.add(tabla),
                        "IDENTITY duplicada para " + tabla
                );
            }
        }

        assertEquals(
                Set.of(
                        "CONCILIACION",
                        "REGISTRO",
                        "RESULTADO"
                ),
                tablasEncontradas
        );
    }
}
