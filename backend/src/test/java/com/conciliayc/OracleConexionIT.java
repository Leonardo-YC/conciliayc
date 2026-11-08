package com.conciliayc;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.NONE
)
class OracleConexionIT {

    @Autowired
    private DataSource dataSource;

    @Test
    void debeConectarConEsquemaOracleExistente()
            throws SQLException {

        assertNotNull(dataSource);

        try (Connection conexion = dataSource.getConnection()) {

            assertFalse(conexion.isClosed());

            String sqlIdentidad = """
                SELECT
                    USER AS USUARIO,
                    SYS_CONTEXT('USERENV', 'CON_NAME') AS PDB
                FROM DUAL
                """;

            try (
                PreparedStatement consulta =
                    conexion.prepareStatement(sqlIdentidad);

                ResultSet resultado = consulta.executeQuery()
            ) {
                assertTrue(resultado.next());

                assertEquals(
                    "CONCILIAYC_APP",
                    resultado.getString("USUARIO")
                );

                assertEquals(
                    "FREEPDB1",
                    resultado.getString("PDB")
                );
            }

            String sqlTablas = """
                SELECT COUNT(*)
                FROM USER_TABLES
                WHERE TABLE_NAME IN (
                    'CONCILIACION',
                    'REGISTRO',
                    'RESULTADO'
                )
                """;

            try (
                PreparedStatement consulta =
                    conexion.prepareStatement(sqlTablas);

                ResultSet resultado = consulta.executeQuery()
            ) {
                assertTrue(resultado.next());

                assertEquals(3, resultado.getInt(1));
            }
        }
    }
}