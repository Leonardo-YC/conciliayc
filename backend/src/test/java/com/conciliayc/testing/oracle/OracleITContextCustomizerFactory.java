package com.conciliayc.testing.oracle;

import java.util.List;
import java.util.Objects;
import java.util.Set;

import javax.sql.DataSource;

import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.Environment;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;
import org.springframework.test.context.MergedContextConfiguration;

/**
 * Fail-closed TestContext registration for the four accredited Oracle IT classes.
 *
 * The factory runs while Spring prepares the test's merged configuration.
 * Its customizer installs a BeanFactoryPostProcessor before refresh; that
 * processor checks final environment properties and bean *definitions* before
 * normal singleton creation. Neither phase requests a JDBC connection.
 *
 * Scope is intentionally limited: plain JUnit tests that do not use Spring
 * TestContext, and arbitrary DriverManager calls, are outside this boundary.
 */
public final class OracleITContextCustomizerFactory implements ContextCustomizerFactory {

    private static final String TEST_PACKAGE = "com.conciliayc.";
    private static final String PROFILE = "oracle-test";
    private static final String EXPECTED_JDBC_URL =
            "jdbc:oracle:thin:@//localhost:1521/FREEPDB1";
    private static final String EXPECTED_USER = "CONCILIAYC_TEST";
    private static final String EXPECTED_DRIVER = "oracle.jdbc.OracleDriver";

    private static final Set<String> APPROVED_CLASSES = Set.of(
            "com.conciliayc.OracleConexionIT",
            "com.conciliayc.persistence.MapeoJpaOracleIT",
            "com.conciliayc.application.PersistenciaConciliacionOracleIT",
            "com.conciliayc.application.ConsultaConciliacionOracleIT"
    );

    private static final Set<String> ALLOWED_DATASOURCE_PROPERTIES = Set.of(
            "spring.datasource.url",
            "spring.datasource.username",
            "spring.datasource.password",
            "spring.datasource.driver-class-name"
    );

    private static final Set<String> ALLOWED_JPA_PROVIDER_PROPERTIES = Set.of(
            "spring.jpa.properties.hibernate.generate_statistics",
            "spring.jpa.properties.hibernate.query.fail_on_pagination_over_collection_fetch"
    );

    @Override
    public ContextCustomizer createContextCustomizer(
            Class<?> testClass, List<ContextConfigurationAttributes> configAttributes) {
        Objects.requireNonNull(testClass, "testClass");
        String name = testClass.getName();

        // Return null for existing unit/MockMvc tests: no change to their bootstrapping.
        if (!name.startsWith(TEST_PACKAGE) || !testClass.getSimpleName().endsWith("OracleIT")) {
            return null;
        }
        if (!APPROVED_CLASSES.contains(name)) {
            throw rejected("clase OracleIT fuera del inventario autorizado");
        }
        if (!AnnotatedElementUtils.hasAnnotation(testClass, OracleIsolatedIT.class)) {
            throw rejected("falta @OracleIsolatedIT en la clase Oracle IT");
        }
        // Existing direct annotations will be removed during the later 07-10 lot.
        // Do not allow two independent @SpringBootTest declarations.
        if (testClass.getDeclaredAnnotation(SpringBootTest.class) != null) {
            throw rejected("@SpringBootTest directo debe reemplazarse por @OracleIsolatedIT");
        }
        return TestOracleCustomizer.INSTANCE;
    }

    /** Enum identity supplies stable equality and hashCode for the context cache. */
    private enum TestOracleCustomizer implements ContextCustomizer {
        INSTANCE;

        @Override
        public void customizeContext(
                ConfigurableApplicationContext context,
                MergedContextConfiguration mergedConfig) {
            requireSingleProfile(mergedConfig.getActiveProfiles());

            // Spring invokes this on refresh after registry post-processors
            // (including @Configuration/@Bean parsing), before regular beans
            // such as DataSource, JPA or repositories are instantiated.
            context.addBeanFactoryPostProcessor(factory ->
                    verifyBeforeSingletons(context.getEnvironment(), factory));
        }
    }

    private static void verifyBeforeSingletons(
            ConfigurableEnvironment environment,
            ConfigurableListableBeanFactory beanFactory) {
        requireSingleProfile(environment.getActiveProfiles());
        verifyEnvironment(environment);
        verifyDataSourceDefinitions(beanFactory);
    }

    private static void requireSingleProfile(String[] profiles) {
        if (profiles.length != 1 || !PROFILE.equals(profiles[0])) {
            throw rejected("el unico perfil activo debe ser oracle-test");
        }
    }

    private static void verifyEnvironment(Environment environment) {
        String jdbcUrl = requiredProcessVariable("TEST_DB_URL");
        String username = requiredProcessVariable("TEST_DB_USER");
        String password = requiredProcessVariable("TEST_DB_PASSWORD");

        if (!EXPECTED_JDBC_URL.equals(jdbcUrl)) {
            throw rejected("TEST_DB_URL fuera del destino local autorizado");
        }
        if (!EXPECTED_USER.equals(username)) {
            throw rejected("TEST_DB_USER distinto de CONCILIAYC_TEST");
        }

        require(environment, "spring.datasource.url", jdbcUrl);
        require(environment, "spring.datasource.username", username);
        require(environment, "spring.datasource.password", password);
        require(environment, "spring.datasource.driver-class-name", EXPECTED_DRIVER);

        require(environment, "spring.jpa.hibernate.ddl-auto", "validate");
        require(environment, "spring.jpa.generate-ddl", "false");
        require(environment, "spring.sql.init.mode", "never");
        require(environment, "spring.jpa.open-in-view", "false");
        require(environment, "spring.flyway.enabled", "false");
        require(environment, "spring.liquibase.enabled", "false");
        require(environment, "spring.main.allow-bean-definition-overriding", "false");
        require(environment, "spring.main.web-application-type", "none");

        // Two specific non-DDL properties are already used by Consulta Oracle IT.
        // They may be omitted, but if provided they must have the safe value.
        for (String key : ALLOWED_JPA_PROVIDER_PROPERTIES) {
            if (environment.containsProperty(key)) {
                require(environment, key, "true");
            }
        }
        // Examine every enumerable source, not only the resolved winning value:
        // detect dangerous shadowed properties as well as active overrides.
        if (environment instanceof ConfigurableEnvironment configurableEnvironment) {
            for (PropertySource<?> source : configurableEnvironment.getPropertySources()) {
                if (!(source instanceof EnumerablePropertySource<?> enumerable)) {
                    continue;
                }
                for (String property : enumerable.getPropertyNames()) {
                    if (property.startsWith("spring.datasource.")
                            && !ALLOWED_DATASOURCE_PROPERTIES.contains(property)) {
                        throw rejected("propiedad datasource no aprobada: " + property);
                    }
                    if (property.startsWith("spring.jpa.properties.")
                            && !ALLOWED_JPA_PROVIDER_PROPERTIES.contains(property)) {
                        throw rejected("propiedad JPA provider no aprobada: " + property);
                    }
                }
            }
        }

        // Check sensitive variants even when supplied by non-enumerable sources.
        for (String property : List.of(
                "spring.datasource.jndi-name",
                "spring.datasource.hikari.jdbc-url",
                "spring.datasource.hikari.data-source-class-name",
                "spring.datasource.hikari.connection-init-sql",
                "spring.datasource.hikari.schema",
                "spring.jpa.properties.hibernate.hbm2ddl.auto",
                "spring.jpa.properties.hibernate.default_schema",
                "spring.jpa.properties.hibernate.default_catalog",
                "spring.jpa.properties.jakarta.persistence.schema-generation.database.action",
                "spring.jpa.properties.jakarta.persistence.schema-generation.scripts.action",
                "spring.jpa.properties.javax.persistence.schema-generation.database.action",
                "spring.jpa.properties.javax.persistence.schema-generation.scripts.action",
                "hibernate.hbm2ddl.auto",
                "jakarta.persistence.schema-generation.database.action")) {
            if (environment.containsProperty(property)) {
                throw rejected("propiedad de conexion/esquema prohibida: " + property);
            }
        }
    }

    private static void verifyDataSourceDefinitions(ConfigurableListableBeanFactory factory) {
        String[] configs = factory.getBeanNamesForType(
                OracleTestDataSourceConfiguration.class, false, false);
        if (configs.length != 1) {
            throw rejected("debe existir una unica configuracion Oracle TEST");
        }

        // allowEagerInit=false avoids constructing FactoryBeans / asking for JDBC.
        String[] dataSources = factory.getBeanNamesForType(DataSource.class, false, false);
        if (dataSources.length != 1 || !"dataSource".equals(dataSources[0])) {
            throw rejected("debe existir un unico bean DataSource denominado dataSource");
        }
        if (!factory.containsBeanDefinition("dataSource")) {
            throw rejected("falta definicion explicita de dataSource protegido");
        }

        BeanDefinition definition = factory.getBeanDefinition("dataSource");
        if (!"oracleTestDataSource".equals(definition.getFactoryMethodName())
                || !configs[0].equals(definition.getFactoryBeanName())) {
            throw rejected("dataSource no proviene de la configuracion protegida");
        }
    }

    private static String requiredProcessVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank() || value.indexOf('\0') >= 0) {
            throw rejected("variable de prueba ausente o invalida: " + name);
        }
        return value;
    }

    private static void require(Environment environment, String key, String expected) {
        if (!Objects.equals(expected, environment.getProperty(key))) {
            // Never include the actual value: it may be a password or URL.
            throw rejected("propiedad de integracion inesperada: " + key);
        }
    }

    private static IllegalStateException rejected(String reason) {
        return new IllegalStateException("P5-B.1 Oracle IT bloqueada: " + reason);
    }
}
