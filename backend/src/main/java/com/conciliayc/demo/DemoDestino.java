package com.conciliayc.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.stereotype.Component;
import java.util.Map;

/** La puerta HTTP y la retención permanecen cerradas hasta contrastar el destino real. */
@Component
@Profile("public-demo")
public class DemoDestino implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final Environment env;
    private final String db, pdb, host;
    private volatile boolean listo;
    public DemoDestino(JdbcTemplate jdbc, Environment env, @Value("${c01.demo.db-name}") String db,
                       @Value("${c01.demo.pdb}") String pdb, @Value("${c01.demo.server-host}") String host) {
        this.jdbc = jdbc; this.env = env; this.db = db; this.pdb = pdb; this.host = host;
    }
    public boolean listo() { return listo; }
    public boolean escriturasHabilitadas() { return listo && env.getProperty("c01.demo.writes-enabled", Boolean.class, false); }
    @Override public void run(ApplicationArguments args) {
        try {
            listo = false;
            DemoConfiguracionDestino.comun(env);
            boolean gestionada = "autonomous".equals(DemoConfiguracionDestino.modo(env));
            if (env.getActiveProfiles().length != 1 || !"public-demo".equals(env.getActiveProfiles()[0]) ||
                    !"CONCILIAYC_DEMO".equals(env.getProperty("spring.datasource.username")) ||
                    !env.getProperty("spring.datasource.url", "").startsWith("jdbc:oracle:thin:@") ||
                    !"127.0.0.1".equals(env.getProperty("server.address")) ||
                    !"none".equalsIgnoreCase(env.getProperty("server.forward-headers-strategy")) ||
                    db.isBlank() || pdb.isBlank() || (!gestionada && host.isBlank()) || "CDB$ROOT".equalsIgnoreCase(pdb)) throw new IllegalStateException();
            exigirDestino();
            // No adoptar datos históricos ajenos al ledger. Se admite reinicio de DEMO ya gestionada.
            Long ajenas = jdbc.queryForObject("SELECT COUNT(*) FROM CONCILIACION C WHERE NOT EXISTS (SELECT 1 FROM C01_DEMO_INTENCION I WHERE I.CONCILIACION_ID=C.ID)", Long.class);
            if (ajenas == null || ajenas != 0) throw new IllegalStateException();
            listo = true;
        } catch (RuntimeException e) { throw new IllegalStateException("STOP: destino público DEMO o esquema auxiliar no acreditado."); }
    }
    void exigirDestino() {
        if ("autonomous".equals(DemoConfiguracionDestino.modo(env))) {
            jdbc.execute((ConnectionCallback<Void>) c -> {
                ConexionAutonomous.verificarIdentidad(c, DemoConfiguracionDestino.identidad(env), ConexionAutonomous.USUARIO, true);
                return null;
            });
            return;
        }
        Map<String,Object> c = jdbc.queryForMap("SELECT SYS_CONTEXT('USERENV','SESSION_USER') U, SYS_CONTEXT('USERENV','CURRENT_SCHEMA') S, SYS_CONTEXT('USERENV','CON_NAME') P, SYS_CONTEXT('USERENV','DB_UNIQUE_NAME') D, SYS_CONTEXT('USERENV','SERVER_HOST') H, SYS_CONTEXT('USERENV','PROXY_USER') X FROM DUAL");
        if (!"CONCILIAYC_DEMO".equals(c.get("U")) || !"CONCILIAYC_DEMO".equals(c.get("S")) || c.get("X") != null ||
                !(c.get("P") instanceof String p && pdb.equalsIgnoreCase(p)) || !(c.get("D") instanceof String d && db.equalsIgnoreCase(d)) || !(c.get("H") instanceof String h && host.equalsIgnoreCase(h)))
            throw new IllegalStateException("Destino DEMO no conforme.");
        String marca = jdbc.queryForObject("SELECT MARCA FROM C01_DEMO_GATE WHERE ID=1", String.class);
        if (!"C01_DEMO_V1".equals(marca)) throw new IllegalStateException("Puerta DEMO ausente.");
    }
}
