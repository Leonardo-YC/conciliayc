package com.conciliayc.config;

import java.net.URI;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Politica CORS minima para la aplicacion local.
 *
 * Un unico origen autorizado, sin credenciales y sin
 * comodines. La configuracion no reemplaza los controles
 * de red ni constituye autenticacion.
 */
@org.springframework.context.annotation.Profile("!public-demo")
@Configuration(proxyBeanMethods = false)
public class CorsLocalConfiguration implements WebMvcConfigurer {

    private static final String[] RUTAS = {
            "/api/v1/conciliaciones",
            "/api/v1/conciliaciones/**"
    };

    private final String origenPermitido;

    public CorsLocalConfiguration(
            @Value("${CORS_ORIGIN:http://localhost:4200}")
            String origenConfigurado
    ) {
        this.origenPermitido =
                validarOrigenUnico(origenConfigurado);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        for (String ruta : RUTAS) {
            registry.addMapping(ruta)
                    .allowedOrigins(origenPermitido)
                    .allowedMethods("GET", "POST")
                    .allowedHeaders("Content-Type", "Accept")
                    .exposedHeaders("Location")
                    .allowCredentials(false)
                    .maxAge(1800);
        }
    }

    private static String validarOrigenUnico(String valor) {
        final String mensaje =
                "CORS_ORIGIN debe contener un unico origen "
                        + "HTTP(S), sin rutas, comodines "
                        + "ni credenciales.";

        if (valor == null
                || valor.isBlank()
                || !valor.equals(valor.strip())
                || valor.indexOf('*') >= 0
                || valor.indexOf(',') >= 0
                || "null".equalsIgnoreCase(valor)
                || valor.chars().anyMatch(
                        Character::isWhitespace
                )) {
            throw new IllegalArgumentException(mensaje);
        }

        try {
            URI uri = URI.create(valor);

            String esquema = uri.getScheme();

            boolean esquemaPermitido =
                    "http".equalsIgnoreCase(esquema)
                    || "https".equalsIgnoreCase(esquema);

            boolean rutaAusente =
                    uri.getRawPath() == null
                    || uri.getRawPath().isEmpty();

            int puerto = uri.getPort();

            boolean puertoValido =
                    puerto == -1
                    || (puerto >= 1 && puerto <= 65535);

            if (!esquemaPermitido
                    || uri.isOpaque()
                    || uri.getHost() == null
                    || uri.getHost().isBlank()
                    || uri.getRawUserInfo() != null
                    || !rutaAusente
                    || uri.getRawQuery() != null
                    || uri.getRawFragment() != null
                    || !puertoValido) {
                throw new IllegalArgumentException(mensaje);
            }

            return valor;

        } catch (IllegalArgumentException excepcion) {
            throw new IllegalArgumentException(
                    mensaje,
                    excepcion
            );
        }
    }
}
