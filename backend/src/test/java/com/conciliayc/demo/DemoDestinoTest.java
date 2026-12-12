package com.conciliayc.demo;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DemoDestinoTest {
    MockEnvironment local(){
        MockEnvironment e=new MockEnvironment();e.setActiveProfiles("public-demo");
        return e.withProperty("spring.datasource.url","jdbc:oracle:thin:@//127.0.0.1:1521/FREEPDB1")
          .withProperty("spring.datasource.username","CONCILIAYC_DEMO").withProperty("server.address","127.0.0.1")
          .withProperty("server.forward-headers-strategy","none").withProperty("c01.demo.db-name","FREE").withProperty("c01.demo.pdb","FREEPDB1")
          .withProperty("c01.demo.server-host","host-local").withProperty("spring.datasource.driver-class-name","oracle.jdbc.OracleDriver")
          .withProperty("spring.datasource.password","synthetic-not-a-secret").withProperty("spring.jpa.hibernate.ddl-auto","none").withProperty("spring.jpa.generate-ddl","false").withProperty("spring.sql.init.mode","never")
          .withProperty("spring.datasource.hikari.maximum-pool-size","4").withProperty("spring.datasource.hikari.connection-timeout","3000");
    }
    Map<String,Object> fila(){var m=new HashMap<String,Object>();m.put("U","CONCILIAYC_DEMO");m.put("S","CONCILIAYC_DEMO");m.put("P","FREEPDB1");m.put("D","FREE");m.put("H","host-local");m.put("X",null);return m;}
    @Test void localConservaIdentidadesYMarca(){
        var e=local();assertDoesNotThrow(()->DemoConfiguracionDestino.validarEntorno(e));var j=mock(JdbcTemplate.class);var m=fila();when(j.queryForMap(anyString())).thenReturn(m);
        when(j.queryForObject("SELECT MARCA FROM C01_DEMO_GATE WHERE ID=1",String.class)).thenReturn("C01_DEMO_V1");when(j.queryForObject(anyString(),eq(Long.class))).thenReturn(0L);
        var d=new DemoDestino(j,e,"FREE","FREEPDB1","host-local");d.run(null);assertTrue(d.listo());assertFalse(d.escriturasHabilitadas());
        for(String k:List.of("U","S","P","D","H","X")){var malo=fila();malo.put(k,"otro");when(j.queryForMap(anyString())).thenReturn(malo);assertThrows(IllegalStateException.class,d::exigirDestino);}
        when(j.queryForMap(anyString())).thenReturn(fila());when(j.queryForObject("SELECT MARCA FROM C01_DEMO_GATE WHERE ID=1",String.class)).thenReturn("OTRA");assertThrows(IllegalStateException.class,()->d.run(null));assertFalse(d.listo());
    }
    @Test void localRechazaHuerfanos(){var e=local();var j=mock(JdbcTemplate.class);when(j.queryForMap(anyString())).thenReturn(fila());when(j.queryForObject("SELECT MARCA FROM C01_DEMO_GATE WHERE ID=1",String.class)).thenReturn("C01_DEMO_V1");when(j.queryForObject(anyString(),eq(Long.class))).thenReturn(1L);var d=new DemoDestino(j,e,"FREE","FREEPDB1","host-local");assertThrows(IllegalStateException.class,()->d.run(null));assertFalse(d.listo());}
    @Test void modosYPerfilesInvalidos(){
        var e=local().withProperty("DEMO_DB_MODE","otro");assertThrows(IllegalStateException.class,()->DemoConfiguracionDestino.validarEntorno(e));
        var e2=local();e2.setActiveProfiles("public-demo","oracle-test");assertThrows(IllegalStateException.class,()->DemoConfiguracionDestino.validarEntorno(e2));
        var e3=local().withProperty("DEMO_DB_MODE","autonomous").withProperty("c01.demo.db-mode","self-managed");assertThrows(IllegalStateException.class,()->DemoConfiguracionDestino.validarEntorno(e3));
        var e4=local().withProperty("DEMO_DB_SERVICE","synthetic_tp.adb.example.com");assertThrows(IllegalStateException.class,()->DemoConfiguracionDestino.validarEntorno(e4));
        var e5=local().withProperty("DEMO_DB_MODE","autonomous");e5.setActiveProfiles("oracle-test");assertThrows(IllegalStateException.class,()->DemoConfiguracionDestino.validarEntorno(e5));
    }
    @Test void appTestNoAlterados(){var e=new MockEnvironment();e.setActiveProfiles("oracle-test");assertDoesNotThrow(()->DemoConfiguracionDestino.validarEntorno(e));}
    @TempDir Path temporal;
    MockEnvironment gestionada()throws Exception {
        Path w=temporal.toRealPath();String h="adb.example.com",s="synthetic_tp.adb.example.com";
        Files.writeString(w.resolve("tnsnames.ora"),"synthetic_tp = (description=(address=(protocol=tcps)(port=1522)(host="+h+"))(connect_data=(service_name="+s+"))(security=(ssl_server_dn_match=yes)))\n");
        // Hash-only preflight fixture, not a real keystore; factory checks actual JKS before connecting.
        Files.writeString(w.resolve("keystore.jks"),"synthetic-key");Files.writeString(w.resolve("truststore.jks"),"synthetic-trust");
        var e=local().withProperty("DEMO_DB_MODE","autonomous").withProperty("c01.demo.db-mode","autonomous").withProperty("c01.demo.server-host","")
          .withProperty("DEMO_DB_USER","CONCILIAYC_DEMO").withProperty("DEMO_DB_PASSWORD","synthetic-not-a-secret").withProperty("spring.datasource.password","synthetic-not-a-secret")
          .withProperty("DEMO_DB_UNIQUE_NAME","FREE").withProperty("DEMO_PDB","FREEPDB1").withProperty("spring.datasource.driver-class-name","oracle.jdbc.OracleDriver")
          .withProperty("spring.jpa.hibernate.ddl-auto","none").withProperty("spring.jpa.generate-ddl","false").withProperty("spring.sql.init.mode","never")
          .withProperty("spring.datasource.hikari.maximum-pool-size","4").withProperty("spring.datasource.hikari.connection-timeout","15000").withProperty("DEMO_POOL_TIMEOUT_MS","15000");
        Map<String,String> campos=Map.of("c01.demo.db-actual-name","FREE","c01.demo.db-service",s,"c01.demo.db-host",h,"c01.demo.db-alias","synthetic_tp","c01.demo.wallet-dir",w.toString(),"c01.demo.wallet-password","synthetic-jks","c01.demo.tns-sha256",ConexionAutonomous.sha(w.resolve("tnsnames.ora")),"c01.demo.keystore-sha256",ConexionAutonomous.sha(w.resolve("keystore.jks")),"c01.demo.truststore-sha256",ConexionAutonomous.sha(w.resolve("truststore.jks")));
        for(var x:campos.entrySet()){e.withProperty(x.getKey(),x.getValue());e.withProperty(DemoConfiguracionDestino.GESTIONADAS.get(x.getKey()),x.getValue());}
        String url=ConexionAutonomous.urlVerificada(DemoConfiguracionDestino.contrato(e));e.withProperty("DEMO_DB_URL",url).withProperty("spring.datasource.url",url);return e;
    }
    @Test void preflightGestionadaCanonicaSinConexion()throws Exception{assertDoesNotThrow(()->DemoConfiguracionDestino.validarEntorno(gestionada()));}
    @Test void preflightRechazaURLAlternativa()throws Exception{var e=gestionada();e.setProperty("spring.datasource.url","jdbc:oracle:thin:@//127.0.0.1:1521/FREEPDB1");assertThrows(IllegalStateException.class,()->DemoConfiguracionDestino.validarEntorno(e));}
    @Test void preflightRechazaOverridePool()throws Exception{var e=gestionada();e.setProperty("spring.datasource.hikari.data-source-properties.oracle.net.ssl_server_dn_match","false");assertThrows(IllegalStateException.class,()->DemoConfiguracionDestino.validarEntorno(e));}
    @Test void preflightRechazaJndiYJpa()throws Exception{var e=gestionada();e.setProperty("spring.datasource.jndi-name","otro");assertThrows(IllegalStateException.class,()->DemoConfiguracionDestino.validarEntorno(e));var e2=gestionada();e2.setProperty("spring.jpa.properties.hibernate.connection.url","otra");assertThrows(IllegalStateException.class,()->DemoConfiguracionDestino.validarEntorno(e2));}
    @Test void preflightRechazaWalletAlterado()throws Exception{var e=gestionada();Files.writeString(temporal.resolve("keystore.jks"),"alterado");assertThrows(IllegalStateException.class,()->DemoConfiguracionDestino.validarEntorno(e));}
    @Test void preflightRechazaDDLAutomatico()throws Exception{var e=gestionada();e.setProperty("spring.jpa.hibernate.ddl-auto","create");assertThrows(IllegalStateException.class,()->DemoConfiguracionDestino.validarEntorno(e));}
}
