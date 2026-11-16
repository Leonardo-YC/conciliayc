package com.conciliayc.testing.oracle;

import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.ConnectionBuilder;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.ShardingKeyBuilder;
import java.sql.Statement;
import java.util.Objects;
import java.util.logging.Logger;

import javax.sql.DataSource;

/**
 * Test-only DataSource boundary for the isolated ConciliaYC Oracle schema.
 *
 * Every connection is checked before it is returned to a caller. This class
 * does not create a pool, select credentials, or register itself as a Spring
 * bean; the test-only configuration must do those things separately.
 *
 * This guard prevents accidental use through this DataSource. It cannot
 * protect JDBC connections created outside it or prevent later session
 * changes made by a caller holding an already validated connection.
 */
public final class GuardedOracleTestDataSource implements DataSource, AutoCloseable {

    private static final String EXPECTED_SESSION_USER = "CONCILIAYC_TEST";
    private static final String EXPECTED_CURRENT_SCHEMA = "CONCILIAYC_TEST";
    private static final String EXPECTED_CONTAINER = "FREEPDB1";

    private static final String IDENTITY_SQL = """
            SELECT SYS_CONTEXT('USERENV', 'SESSION_USER'),
                   SYS_CONTEXT('USERENV', 'CURRENT_SCHEMA'),
                   SYS_CONTEXT('USERENV', 'CON_NAME')
            FROM DUAL
            """;

    private static final int IDENTITY_QUERY_TIMEOUT_SECONDS = 10;

    private final DataSource delegate;

    public GuardedOracleTestDataSource(DataSource delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public Connection getConnection() throws SQLException {
        final Connection connection = delegate.getConnection();
        if (connection == null) {
            throw new SQLException("P5-B.1: el datasource no entrego una conexion.");
        }

        try {
            verifyIdentity(connection);
            return connection;
        } catch (SQLException | RuntimeException | Error failure) {
            try {
                connection.close();
            } catch (SQLException | RuntimeException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    private static void verifyIdentity(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.setQueryTimeout(IDENTITY_QUERY_TIMEOUT_SECONDS);

            try (ResultSet resultSet = statement.executeQuery(IDENTITY_SQL)) {
                if (!resultSet.next()) {
                    throw new SQLException("P5-B.1: consulta de identidad sin resultado.");
                }

                final String sessionUser = resultSet.getString(1);
                final String currentSchema = resultSet.getString(2);
                final String containerName = resultSet.getString(3);

                if (!EXPECTED_SESSION_USER.equals(sessionUser)
                        || !EXPECTED_CURRENT_SCHEMA.equals(currentSchema)
                        || !EXPECTED_CONTAINER.equals(containerName)) {
                    throw new SQLException("P5-B.1: identidad Oracle no autorizada. Conexion rechazada.");
                }

                if (resultSet.next()) {
                    throw new SQLException("P5-B.1: consulta de identidad con filas inesperadas.");
                }
            }
        }
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        throw new SQLFeatureNotSupportedException(
                "P5-B.1: no se permite sustituir las credenciales del datasource protegido.");
    }

    @Override
    public ConnectionBuilder createConnectionBuilder() throws SQLException {
        throw new SQLFeatureNotSupportedException(
                "P5-B.1: ConnectionBuilder deshabilitado en pruebas Oracle.");
    }

    @Override
    public ShardingKeyBuilder createShardingKeyBuilder() throws SQLException {
        throw new SQLFeatureNotSupportedException(
                "P5-B.1: ShardingKeyBuilder deshabilitado en pruebas Oracle.");
    }

    @Override
    public <T> T unwrap(Class<T> iface) throws SQLException {
        if (iface != null && iface.isInstance(this)) {
            return iface.cast(this);
        }
        throw new SQLException("P5-B.1: acceso al datasource interno no permitido.");
    }

    @Override
    public boolean isWrapperFor(Class<?> iface) {
        return iface != null && iface.isInstance(this);
    }

    @Override
    public PrintWriter getLogWriter() throws SQLException {
        return delegate.getLogWriter();
    }

    @Override
    public void setLogWriter(PrintWriter out) throws SQLException {
        delegate.setLogWriter(out);
    }

    @Override
    public void setLoginTimeout(int seconds) throws SQLException {
        delegate.setLoginTimeout(seconds);
    }

    @Override
    public int getLoginTimeout() throws SQLException {
        return delegate.getLoginTimeout();
    }

    @Override
    public Logger getParentLogger() throws SQLFeatureNotSupportedException {
        return delegate.getParentLogger();
    }

    @Override
    public void close() throws Exception {
        if (delegate instanceof AutoCloseable closeable) {
            closeable.close();
        }
    }
}
