package com.conciliayc.demo;

import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
@Profile("public-demo")
@EnableScheduling
public class DemoRetencion {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(DemoRetencion.class);
    private final DemoDestino destino;
    private final DemoPersistencia persistencia;
    private final AtomicBoolean fallo = new AtomicBoolean();
    public DemoRetencion(DemoDestino destino, DemoPersistencia persistencia) { this.destino=destino; this.persistencia=persistencia; }
    public boolean fallo() { return fallo.get(); }
    @Scheduled(fixedDelay=300000, initialDelay=60000)
    public void ejecutar() {
        if (!destino.escriturasHabilitadas()) return;
        try { persistencia.retener(); fallo.set(false); LOG.info("DEMO_RETENCION_OK"); }
        catch (DemoRechazo e) {
            if (!"DEMO_OCUPADA".equals(e.codigo())) { fallo.set(true); LOG.warn("DEMO_RETENCION_STOP codigo={}", e.codigo()); }
        }
        catch (RuntimeException e) {
            fallo.set(true);
            int codigoSql = 0;
            for (Throwable causa=e; causa!=null; causa=causa.getCause()) {
                if (causa instanceof java.sql.SQLException sql) { codigoSql=sql.getErrorCode(); break; }
            }
            LOG.warn("DEMO_RETENCION_STOP tipo={} codigoSql={}", e.getClass().getSimpleName(), codigoSql);
        }
    }
}
