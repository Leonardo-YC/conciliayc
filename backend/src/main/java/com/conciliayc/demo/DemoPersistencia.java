package com.conciliayc.demo;

import com.conciliayc.api.ConciliacionResponseMapper;
import com.conciliayc.api.dto.CrearConciliacionResponse;
import com.conciliayc.application.ServicioConciliacion;
import com.conciliayc.application.ServicioConsultaConciliacion;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

@Service
@Profile("public-demo")
public class DemoPersistencia {
    // Valores candidatos, no habilitan por sí mismos publicación. Ventanas móviles Oracle.
    static final int MAX_SESION = 3, MAX_IP = 10, MAX_GLOBAL = 100, MAX_ACTIVAS = 500;
    private static final String VIGENTE = "CREADA_EN > SYSTIMESTAMP - INTERVAL '24' HOUR";
    private final JdbcTemplate jdbc;
    private final DemoDestino destino;
    private final ServicioConciliacion motor;
    private final ServicioConsultaConciliacion consulta;
    private final ConciliacionResponseMapper mapper;
    public DemoPersistencia(JdbcTemplate jdbc, DemoDestino destino, ServicioConciliacion motor, ServicioConsultaConciliacion consulta, ConciliacionResponseMapper mapper) {
        this.jdbc = jdbc; this.destino = destino; this.motor = motor; this.consulta = consulta; this.mapper = mapper;
    }
    static String intencion(String valor) {
        if (valor == null || !valor.matches("[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}"))
            throw new DemoRechazo(400, "DEMO_INTENCION", "La intención de creación no es válida.");
        return UUID.fromString(valor).toString();
    }
    // JdbcTemplate entrega un ConnectionProxy; comprobar su conexion subyacente.
    static boolean conexionTransaccional(java.sql.Connection c, javax.sql.DataSource ds) throws SQLException {
        return !c.getAutoCommit() && DataSourceUtils.isConnectionTransactional(DataSourceUtils.getTargetConnection(c),ds);
    }
    private void bloquear() {
        if (!destino.escriturasHabilitadas()) throw DemoRechazo.incierto();
        // Fallar antes del motor si JDBC no participa en la transacción Spring activa.
        if (!TransactionSynchronizationManager.isActualTransactionActive() || jdbc.getDataSource() == null ||
                !Boolean.TRUE.equals(jdbc.execute((ConnectionCallback<Boolean>) c -> conexionTransaccional(c,jdbc.getDataSource()))))
            throw DemoRechazo.incierto();
        destino.exigirDestino();
        try {
            Integer id = jdbc.queryForObject("SELECT ID FROM C01_DEMO_GATE WHERE ID=1 FOR UPDATE NOWAIT", Integer.class);
            if (id == null || id != 1) throw DemoRechazo.incierto();
        } catch (DataAccessException e) {
            for (Throwable causa = e; causa != null; causa = causa.getCause())
                if (causa instanceof SQLException sql && sql.getErrorCode() == 54) throw DemoRechazo.ocupada();
            throw e;
        }
    }
    private long contar(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args); if (n == null) throw DemoRechazo.incierto(); return n;
    }
    /** Un único transaction manager JPA/DataSource: puerta, motor, ledger y respuesta lógica.
     * Si hay rollback no queda ninguna propiedad/conciliación parcial. Replay no crea otra fila. */
    @Transactional(rollbackFor = Exception.class)
    public CrearConciliacionResponse crear(String sesion, String ip, String clave, byte[] a, byte[] b) {
        clave = intencion(clave);
        DemoArchivos.exigir(a,b); // Antes de la puerta y de cualquier DML.
        bloquear();
        List<Long> previas = jdbc.query("SELECT CASE WHEN " + VIGENTE + " THEN NVL(CONCILIACION_ID,0) ELSE 0 END FROM C01_DEMO_INTENCION WHERE SESION_HASH=? AND INTENCION=?", (rs,n)->rs.getLong(1), sesion, clave);
        if (!previas.isEmpty()) {
            long id = previas.getFirst();
            if (id == 0) throw new DemoRechazo(410, "DEMO_EXPIRADA", "La intención ya no está disponible.");
            var d = mapper.mapear(consulta.obtenerConciliacion(id));
            return new CrearConciliacionResponse(d.id(), d.versionReglas(), d.filasA(), d.filasB(), d.totalResultados(), d.conteos());
        }
        if (contar("SELECT COUNT(*) FROM C01_DEMO_INTENCION WHERE SESION_HASH=? AND CREADA_EN > SYSTIMESTAMP - INTERVAL '1' HOUR", sesion) >= MAX_SESION ||
            contar("SELECT COUNT(*) FROM C01_DEMO_INTENCION WHERE IP_HASH=? AND CREADA_EN > SYSTIMESTAMP - INTERVAL '1' HOUR", ip) >= MAX_IP ||
            contar("SELECT COUNT(*) FROM C01_DEMO_INTENCION WHERE " + VIGENTE) >= MAX_GLOBAL ||
            contar("SELECT COUNT(*) FROM CONCILIACION") >= MAX_ACTIVAS) throw DemoRechazo.cuota();
        var resumen = motor.ejecutar(DemoArchivos.NOMBRE_A,a,DemoArchivos.NOMBRE_B,b);
        if (jdbc.update("INSERT INTO C01_DEMO_INTENCION(SESION_HASH,IP_HASH,INTENCION,CONCILIACION_ID) VALUES(?,?,?,?)", sesion,ip,clave,resumen.id()) != 1)
            throw DemoRechazo.incierto();
        return mapper.mapear(resumen,motor.versionReglas());
    }
    public boolean pertenece(String sesion, long id) {
        return contar("SELECT COUNT(*) FROM C01_DEMO_INTENCION WHERE SESION_HASH=? AND CONCILIACION_ID=? AND " + VIGENTE, sesion,id) == 1;
    }
    public String recuperar(String sesion, String clave) {
        List<Long> ids = jdbc.query("SELECT CONCILIACION_ID FROM C01_DEMO_INTENCION WHERE SESION_HASH=? AND INTENCION=? AND CONCILIACION_ID IS NOT NULL AND " + VIGENTE, (rs,n)->rs.getLong(1),sesion,intencion(clave));
        if (ids.size() != 1) throw DemoRechazo.noEncontrada();
        return Long.toString(ids.getFirst());
    }
    /** Retención solo sobre identificadores del ledger. Tombstones hasta 72h, más que la sesión 48h. */
    @Transactional(rollbackFor = Exception.class)
    public void retener() {
        bloquear();
        List<Long> ids = jdbc.query("SELECT CONCILIACION_ID FROM C01_DEMO_INTENCION WHERE CONCILIACION_ID IS NOT NULL AND CREADA_EN <= SYSTIMESTAMP - INTERVAL '24' HOUR",(rs,n)->rs.getLong(1));
        for (long id : ids) {
            if (jdbc.update("UPDATE C01_DEMO_INTENCION SET CONCILIACION_ID=NULL WHERE CONCILIACION_ID=?",id) != 1) throw DemoRechazo.incierto();
            jdbc.update("DELETE FROM RESULTADO WHERE CONCILIACION_ID=?",id);
            jdbc.update("DELETE FROM REGISTRO WHERE CONCILIACION_ID=?",id);
            if (jdbc.update("DELETE FROM CONCILIACION WHERE ID=?",id) != 1) throw DemoRechazo.incierto();
        }
        jdbc.update("DELETE FROM C01_DEMO_INTENCION WHERE CONCILIACION_ID IS NULL AND CREADA_EN <= SYSTIMESTAMP - INTERVAL '72' HOUR");
    }
}
