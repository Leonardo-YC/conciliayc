package com.conciliayc.testing.oracle;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Shared test-only Spring bootstrap for isolated Oracle integration tests.
 *
 * Future adaptations of the four existing *OracleIT classes must replace
 * their direct @SpringBootTest with this composed annotation, preserving any
 * class-specific non-security properties via @TestPropertySource.
 *
 * This annotation alone is not an enforcement mechanism. Registration of
 * the separate fail-closed ContextCustomizerFactory is still pending.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles(profiles = "oracle-test", inheritProfiles = false)
@Import(OracleTestDataSourceConfiguration.class)
public @interface OracleIsolatedIT {
}
