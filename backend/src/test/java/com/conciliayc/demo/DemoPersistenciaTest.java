package com.conciliayc.demo;

import com.conciliayc.api.ConciliacionResponseMapper;
import com.conciliayc.application.ServicioConciliacion;
import com.conciliayc.application.ServicioConsultaConciliacion;
import com.conciliayc.application.DetalleConciliacionLectura;
import com.conciliayc.application.ResumenConciliacionPersistida;
import com.conciliayc.domain.model.TipoResultado;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Dobles de colaboración: no equivalen a ejecución ni concurrencia Oracle. */
class DemoPersistenciaTest {
    private static final String KEY="b5d0a2c1-1234-4abc-8def-0123456789ab";
    private JdbcTemplate jdbc; private DemoDestino destino; private ServicioConciliacion motor;
    private ServicioConsultaConciliacion consulta; private DemoPersistencia servicio;
    @BeforeEach void preparar() {
        jdbc=mock(JdbcTemplate.class); destino=mock(DemoDestino.class); motor=mock(ServicioConciliacion.class); consulta=mock(ServicioConsultaConciliacion.class);
        servicio=new DemoPersistencia(jdbc,destino,motor,consulta,new ConciliacionResponseMapper());
    }
    @AfterEach void limpiar() { TransactionSynchronizationManager.setActualTransactionActive(false); }
    private void puerta(List<Long> previa) {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        when(destino.escriturasHabilitadas()).thenReturn(true);
        when(jdbc.getDataSource()).thenReturn(mock(DataSource.class));
        when(jdbc.execute(ArgumentMatchers.<ConnectionCallback<Boolean>>any())).thenReturn(true);
        when(jdbc.queryForObject("SELECT ID FROM C01_DEMO_GATE WHERE ID=1 FOR UPDATE NOWAIT",Integer.class)).thenReturn(1);
        when(jdbc.query(contains("SELECT CASE WHEN"),ArgumentMatchers.<RowMapper<Long>>any(),eq("sesion"),eq(KEY))).thenReturn(previa);
    }
    private static EnumMap<TipoResultado,Long> conteos() {
        var c=new EnumMap<TipoResultado,Long>(TipoResultado.class);
        for(var tipo:TipoResultado.values()) c.put(tipo,tipo==TipoResultado.AMBIGUA_A?2L:1L); return c;
    }
    @Test void archivoAjenoRechazadoAntesDeJdbcYMotor() throws Exception {
        var ex=assertThrows(DemoRechazo.class,()->servicio.crear("sesion","ip",KEY,new byte[]{1},DemoArchivosTest.recurso(DemoArchivos.NOMBRE_B)));
        assertEquals("DEMO_ARCHIVOS",ex.codigo()); verifyNoInteractions(jdbc,destino,motor,consulta);
    }
    @Test void cuotaSesionRechazaAntesDelMotor() throws Exception {
        puerta(List.of()); when(jdbc.queryForObject(contains("SESION_HASH=? AND CREADA_EN"),eq(Long.class),eq("sesion"))).thenReturn(3L);
        var ex=assertThrows(DemoRechazo.class,()->servicio.crear("sesion","ip",KEY,DemoArchivosTest.recurso(DemoArchivos.NOMBRE_A),DemoArchivosTest.recurso(DemoArchivos.NOMBRE_B)));
        assertEquals("DEMO_CUOTA",ex.codigo()); verifyNoInteractions(motor,consulta);
    }
    @Test void mismaIntencionDevuelveMismoIdSinMotor() throws Exception {
        puerta(List.of(61L)); when(consulta.obtenerConciliacion(61L)).thenReturn(new DetalleConciliacionLectura(61,LocalDateTime.of(2026,11,25,0,0),DemoArchivos.NOMBRE_A,DemoArchivos.NOMBRE_B,DemoArchivos.HASH_A,DemoArchivos.HASH_B,6,5,"C01-RN-1.0",9,conteos()));
        var respuesta=servicio.crear("sesion","ip",KEY,DemoArchivosTest.recurso(DemoArchivos.NOMBRE_A),DemoArchivosTest.recurso(DemoArchivos.NOMBRE_B));
        assertEquals(61L,respuesta.id()); verifyNoInteractions(motor);
    }
    @Test void nuevaIntencionPersistePropiedadDespuesDelMotor() throws Exception {
        puerta(List.of());
        when(jdbc.queryForObject("SELECT COUNT(*) FROM C01_DEMO_INTENCION WHERE SESION_HASH=? AND CREADA_EN > SYSTIMESTAMP - INTERVAL '1' HOUR", Long.class, "sesion")).thenReturn(0L);
        when(jdbc.queryForObject("SELECT COUNT(*) FROM C01_DEMO_INTENCION WHERE IP_HASH=? AND CREADA_EN > SYSTIMESTAMP - INTERVAL '1' HOUR", Long.class, "ip")).thenReturn(0L);
        when(jdbc.queryForObject("SELECT COUNT(*) FROM C01_DEMO_INTENCION WHERE CREADA_EN > SYSTIMESTAMP - INTERVAL '24' HOUR", Long.class, new Object[0])).thenReturn(0L);
        when(jdbc.queryForObject("SELECT COUNT(*) FROM CONCILIACION", Long.class, new Object[0])).thenReturn(0L);
        byte[] a=DemoArchivosTest.recurso(DemoArchivos.NOMBRE_A),b=DemoArchivosTest.recurso(DemoArchivos.NOMBRE_B);
        when(motor.ejecutar(DemoArchivos.NOMBRE_A,a,DemoArchivos.NOMBRE_B,b)).thenReturn(new ResumenConciliacionPersistida(62,6,5,conteos()));
        when(motor.versionReglas()).thenReturn("C01-RN-1.0");
        when(jdbc.update(contains("INSERT INTO C01_DEMO_INTENCION"),eq("sesion"),eq("ip"),eq(KEY),eq(62L))).thenReturn(1);
        assertEquals(62,servicio.crear("sesion","ip",KEY,a,b).id());
        var orden=inOrder(motor,jdbc); orden.verify(motor).ejecutar(DemoArchivos.NOMBRE_A,a,DemoArchivos.NOMBRE_B,b);
        orden.verify(jdbc).update(contains("INSERT INTO C01_DEMO_INTENCION"),eq("sesion"),eq("ip"),eq(KEY),eq(62L));
    }
}
