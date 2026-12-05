package com.conciliayc.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

/** Defensa adicional ante proxy público dirigido por error al perfil local.
 * No sustituye aislamiento de red ni configuración obligatoria del proxy. */
@Component
@Profile("!public-demo")
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RechazoProxyEnLocal extends OncePerRequestFilter {
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain) throws IOException,ServletException {
        if (req.getHeader("X-C01-Proto") != null || req.getHeader("X-C01-Client-IP") != null || req.getHeader("X-C01-Session") != null || req.getHeader("X-C01-Intencion") != null || req.getHeader("X-C01-CSRF") != null) {
            res.setStatus(404); res.setHeader("Cache-Control","no-store"); return;
        }
        chain.doFilter(req,res);
    }
}
