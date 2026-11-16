package com.conciliayc.testing.oracle;

import java.util.Objects;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.core.env.Environment;

/**
 * Only the oracle-test profile may create this test-only DataSource.
 *
 * Credentials come solely from TEST_DB_* process environment variables;
 * Spring datasource properties must agree but never supply credentials.
 * Hikari is a private delegate, not a separately published bean.
 *
 * The GuardedOracleTestDataSource verifies each borrowed connection before
 * exposing it to JPA/repositories. A later test-context gate must still
 * prohibit other DataSource beans and unguarded JDBC creation paths.
 */
@TestConfiguration(proxyBeanMethods = false)
@Profile("oracle-test")
public class OracleTestDataSourceConfiguration {

    private static final String PROFILE = "oracle-test";
    private static final String EXPECTED_USER = "CONCILIAYC_TEST";
    private static final String EXPECTED_JDBC_URL =
            "jdbc:oracle:thin:@//localhost:1521/FREEPDB1";
    private static final String ORACLE_DRIVER = "oracle.jdbc.OracleDriver";

    @Bean(name = "dataSource", destroyMethod = "close")
    @Primary
    public DataSource oracleTestDataSource(Environment environment) {
        Objects.requireNonNull(environment, "environment");
        requireOnlyOracleTestProfile(environment);

        final String jdbcUrl = requireProcessEnvironment("TEST_DB_URL");
        final String username = requireProcessEnvironment("TEST_DB_USER");
        final String password = requireProcessEnvironment("TEST_DB_PASSWORD");

        if (!EXPECTED_JDBC_URL.equals(jdbcUrl)) {
            throw unsafeConfiguration("TEST_DB_URL no apunta al servicio local autorizado");
        }
        if (!EXPECTED_USER.equals(username)) {
            throw unsafeConfiguration("TEST_DB_USER no es el usuario de pruebas autorizado");
        }

        // Reject test-property overrides instead of trusting them as a source.
        // No password, URL or external value is included in exception messages.
        requireProperty(environment, "spring.datasource.url", jdbcUrl);
        requireProperty(environment, "spring.datasource.username", username);
        requireProperty(environment, "spring.datasource.password", password);
        requireProperty(environment, "spring.datasource.driver-class-name", ORACLE_DRIVER);

        requireProperty(environment, "spring.jpa.hibernate.ddl-auto", "validate");
        requireProperty(environment, "spring.jpa.generate-ddl", "false");
        requireProperty(environment, "spring.sql.init.mode", "never");
        requireProperty(environment, "spring.flyway.enabled", "false");
        requireProperty(environment, "spring.liquibase.enabled", "false");
        requireProperty(environment, "spring.main.allow-bean-definition-overriding", "false");

        // Do not permit competing native DDL or schema targeting properties.
        rejectIfConfigured(environment, "spring.jpa.properties.hibernate.hbm2ddl.auto");
        rejectIfConfigured(environment, "spring.jpa.properties.hibernate.default_schema");
        rejectIfConfigured(environment, "spring.jpa.properties.hibernate.default_catalog");
        rejectIfConfigured(environment,
                "spring.jpa.properties.jakarta.persistence.schema-generation.database.action");
        rejectIfConfigured(environment,
                "spring.jpa.properties.jakarta.persistence.schema-generation.scripts.action");
        rejectIfConfigured(environment,
                "spring.jpa.properties.javax.persistence.schema-generation.database.action");
        rejectIfConfigured(environment,
                "spring.jpa.properties.javax.persistence.schema-generation.scripts.action");
        rejectIfConfigured(environment, "spring.datasource.hikari.connection-init-sql");
        rejectIfConfigured(environment, "spring.datasource.hikari.schema");

        // HikariDataSource's no-arg constructor does not open a connection.
        // Do not use new HikariDataSource(HikariConfig), which starts a pool.
        final HikariDataSource pool = new HikariDataSource();
        try {
            pool.setPoolName("conciliayc-oracle-test");
            pool.setJdbcUrl(jdbcUrl);
            pool.setUsername(username);
            pool.setPassword(password);
            pool.setDriverClassName(ORACLE_DRIVER);
            pool.setMaximumPoolSize(2);
            pool.setMinimumIdle(0);
            pool.setConnectionTimeout(10_000);
            pool.setValidationTimeout(5_000);
            pool.setRegisterMbeans(false);
            pool.setAllowPoolSuspension(false);

            // Only the wrapper is exposed as a Spring DataSource bean.
            return new GuardedOracleTestDataSource(pool);
        } catch (RuntimeException | Error failure) {
            pool.close();
            throw failure;
        }
    }

    private static void requireOnlyOracleTestProfile(Environment environment) {
        final String[] active = environment.getActiveProfiles();
        if (active.length != 1 || !PROFILE.equals(active[0])) {
            throw unsafeConfiguration("oracle-test debe ser el unico perfil activo");
        }
    }

    private static String requireProcessEnvironment(String name) {
        final String value = System.getenv(name);
        if (value == null || value.isBlank() || value.indexOf('\0') >= 0) {
            throw unsafeConfiguration("variable TEST obligatoria ausente o invalida: " + name);
        }
        return value;
    }

    private static void requireProperty(Environment env, String property, String expected) {
        final String actual = env.getProperty(property);
        if (!Objects.equals(actual, expected)) {
            throw unsafeConfiguration("propiedad de integracion inesperada: " + property);
        }
    }

    private static void rejectIfConfigured(Environment environment, String property) {
        if (environment.containsProperty(property)) {
            throw unsafeConfiguration("propiedad prohibida para integracion: " + property);
        }
    }

    private static IllegalStateException unsafeConfiguration(String reason) {
        return new IllegalStateException("P5-B.1: configuracion Oracle TEST rechazada: " + reason);
    }
}
