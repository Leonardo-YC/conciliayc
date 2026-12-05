package com.conciliayc.demo;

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
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.regex.Pattern;

@Component
@Profile("public-demo")
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class DemoFiltro extends OncePerRequestFilter {
    private static final Pattern GET_ID = Pattern.compile("/api/v1/conciliaciones/([1-9][0-9]{0,18})(?:/resultados)?");
    private static final Pattern INTENCION = Pattern.compile("/api/v1/demo/intenciones/[a-f0-9-]{36}");
    private final DemoDestino destino;
    private final DemoSesion sesiones;
    private final DemoPersistencia persistencia;
    private final DemoRetencion retencion;
    // Admisión HTTP antes de multipart; la puerta Oracle impone el límite global de escritura.
    private final Semaphore admision = new Semaphore(1);
    public DemoFiltro(DemoDestino destino, DemoSesion sesiones, DemoPersistencia persistencia, DemoRetencion retencion) {
        this.destino=destino; this.sesiones=sesiones; this.persistencia=persistencia; this.retencion=retencion;
    }
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain) throws ServletException,IOException {
        res.setHeader("Cache-Control","no-store"); res.setHeader("X-Content-Type-Options","nosniff");
        boolean permiso = false;
        try {
            if (!destino.listo()) throw DemoRechazo.incierto();
            String ip = sesiones.ipConfiable(req);
            if (ip == null) throw DemoRechazo.noEncontrada();
            String ruta=req.getRequestURI(), metodo=req.getMethod();
            if (!req.getContextPath().isEmpty()) throw DemoRechazo.noEncontrada();
            if ("GET".equals(metodo) && "/api/v1/demo/session".equals(ruta)) {
                if (!"1".equals(req.getHeader("X-C01-Session"))) throw DemoRechazo.noEncontrada();
                if (!destino.escriturasHabilitadas() || retencion.fallo()) throw DemoRechazo.incierto();
                chain.doFilter(req,res); return;
            }
            boolean post = "POST".equals(metodo) && "/api/v1/conciliaciones".equals(ruta);
            var m = GET_ID.matcher(ruta);
            boolean lectura = "GET".equals(metodo) && m.matches();
            boolean recuperar = "GET".equals(metodo) && INTENCION.matcher(ruta).matches();
            if (!post && !lectura && !recuperar) throw DemoRechazo.noEncontrada();
            String token = sesiones.leer(req);
            if (token == null) {
                if (post) throw new DemoRechazo(403,"DEMO_SESION","Sesión pública no disponible. No se inició la creación.");
                throw DemoRechazo.noEncontrada();
            }
            String sesion = sesiones.propietario(token);
            req.setAttribute(DemoSesion.SESION,sesion); req.setAttribute(DemoSesion.IP,ip);
            if (lectura) {
                long id; try { id = Long.parseLong(m.group(1)); } catch (NumberFormatException e) { throw DemoRechazo.noEncontrada(); }
                if (!persistencia.pertenece(sesion,id)) throw DemoRechazo.noEncontrada();
            }
            if (post) {
                if (!sesiones.csrfValido(token,req.getHeader("Origin"),req.getHeader("X-C01-CSRF")))
                    throw new DemoRechazo(403,"DEMO_CSRF","Solicitud de creación no autorizada.");
                DemoPersistencia.intencion(req.getHeader("X-C01-Intencion"));
                if (!destino.escriturasHabilitadas() || retencion.fallo()) throw DemoRechazo.incierto();
                if (!admision.tryAcquire()) throw DemoRechazo.ocupada(); permiso=true;
                if (req.getContentLengthLong() > 16384) throw new DemoRechazo(422,"DEMO_ARCHIVOS","Solicitud de archivos oficiales demasiado grande.");
            }
            chain.doFilter(req,res);
        } catch (DemoRechazo e) { if (!res.isCommitted()) error(res,e); }
          catch (RuntimeException | ServletException e) { if (!res.isCommitted()) error(res,DemoRechazo.incierto()); }
        finally { if (permiso) admision.release(); }
    }
    // Solo mensajes constantes controlados; no interpolar entrada del cliente.
    private static void error(HttpServletResponse res, DemoRechazo e) throws IOException {
        res.resetBuffer(); res.setStatus(e.estado()); res.setContentType("application/json;charset=UTF-8");
        if (e.estado()==429) res.setHeader("Retry-After","60");
        res.getWriter().write("{\"codigo\":\""+e.codigo()+"\",\"mensaje\":\""+e.getMessage()+"\",\"fecha\":\""+Instant.now()+"\",\"traceId\":\""+UUID.randomUUID()+"\",\"detalles\":[]}");
    }
}
