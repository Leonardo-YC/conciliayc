package com.conciliayc.demo;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.Environment;
import org.springframework.core.env.PropertySource;
import org.springframework.jdbc.datasource.AbstractDataSource;
import javax.sql.DataSource;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;

/** Both DEMO pools are guarded before pooling; APP/TEST retain ordinary Boot auto-configuration. */
@Configuration(proxyBeanMethods=false)
public class DemoConfiguracionDestino {
    static String valor(Environment e,String k) { return e.getProperty(k,""); }
    static void exigir(boolean b,String c) { ConexionAutonomous.exigir(b,c); }
    static String modo(Environment e) {
        String crudo=e.getProperty("DEMO_DB_MODE");
        String m=e.getProperty("c01.demo.db-mode",crudo==null?"self-managed":crudo);
        exigir("self-managed".equals(m)||"autonomous".equals(m),"DEMO_MODO_INVALIDO");
        exigir(crudo==null||crudo.equals(m),"DEMO_MODO_CONTRADICTORIO");return m;
    }
    static void comun(Environment e) {
        exigir(e.getActiveProfiles().length==1 && "public-demo".equals(e.getActiveProfiles()[0]),"PERFIL_DEMO_EXCLUSIVO");
        exigir("CONCILIAYC_DEMO".equals(valor(e,"spring.datasource.username")) && valor(e,"spring.datasource.url").startsWith("jdbc:oracle:thin:@"),"DATASOURCE_DEMO");
        exigir("127.0.0.1".equals(valor(e,"server.address")) && "none".equalsIgnoreCase(valor(e,"server.forward-headers-strategy")),"SERVIDOR_DEMO");
        String db=valor(e,"c01.demo.db-name"), pdb=valor(e,"c01.demo.pdb");
        exigir(!db.isBlank()&&!pdb.isBlank()&&!"CDB$ROOT".equalsIgnoreCase(pdb),"IDENTIDAD_CONFIG");
    }
    static ConexionAutonomous.Identidad identidad(Environment e) {
        return new ConexionAutonomous.Identidad(valor(e,"c01.demo.db-name"),valor(e,"c01.demo.pdb"),valor(e,"c01.demo.db-actual-name"),valor(e,"c01.demo.db-service"));
    }
    static ConexionAutonomous.Contrato contrato(Environment e) {
        return new ConexionAutonomous.Contrato(identidad(e),valor(e,"c01.demo.db-host"),valor(e,"c01.demo.db-alias"),Path.of(valor(e,"c01.demo.wallet-dir")),valor(e,"c01.demo.tns-sha256"),valor(e,"c01.demo.keystore-sha256"),valor(e,"c01.demo.truststore-sha256"));
    }
    static final Map<String,String> GESTIONADAS=Map.ofEntries(
        Map.entry("c01.demo.db-actual-name","DEMO_DB_NAME"),Map.entry("c01.demo.db-service","DEMO_DB_SERVICE"),Map.entry("c01.demo.db-host","DEMO_DB_HOST"),Map.entry("c01.demo.db-alias","DEMO_DB_ALIAS"),Map.entry("c01.demo.wallet-dir","DEMO_WALLET_DIR"),Map.entry("c01.demo.wallet-password","DEMO_WALLET_PASSWORD"),Map.entry("c01.demo.tns-sha256","DEMO_TNS_SHA256"),Map.entry("c01.demo.keystore-sha256","DEMO_KEYSTORE_SHA256"),Map.entry("c01.demo.truststore-sha256","DEMO_TRUSTSTORE_SHA256"));
    static final Set<String> PERMITIDAS=Set.of("springdatasourceurl","springdatasourceusername","springdatasourcepassword","springdatasourcedriverclassname","springdatasourcehikarimaximumpoolsize","springdatasourcehikariconnectiontimeout","springdatasourcehikariminimumidle");
    static void comprobarAlternativas(Environment e) {
        exigir(e instanceof ConfigurableEnvironment,"ENTORNO_NO_INSPECCIONABLE");
        for(PropertySource<?> ps:((ConfigurableEnvironment)e).getPropertySources()) {
            if(ps instanceof EnumerablePropertySource<?> en) for(String raw:en.getPropertyNames()) {
                String k=raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
                if(k.startsWith("springdatasource")) exigir(PERMITIDAS.contains(k),"DATASOURCE_PROPIEDAD_ALTERNATIVA");
                exigir(!k.startsWith("springjpaproperties") && !k.startsWith("jakartapersistencejdbc") && !k.startsWith("hibernateconnection") && !k.startsWith("hibernatehbm2ddl"),"JPA_CONFIG_ALTERNATIVA");
            }
        }
    }
    static void directo(Environment e,String k,String externo) {
        String x=e.getProperty(externo);exigir(x!=null && !x.isBlank() && x.equals(valor(e,k)),"CONFIG_EXTERNA_CONTRADICTORIA");
    }
    static long timeout(Environment e) {
        String t=valor(e,"spring.datasource.hikari.connection-timeout");
        exigir(t.matches("[0-9]{1,5}"),"POOL_TIMEOUT");long n=Long.parseLong(t);
        exigir(n>=10000&&n<=30000,"POOL_TIMEOUT");return n;
    }
    static void validarEntorno(Environment e) {
        String m=modo(e);boolean publico=Arrays.asList(e.getActiveProfiles()).contains("public-demo");
        if(!publico && "self-managed".equals(m)) return; // unchanged APP/TEST
        comun(e);
        comprobarAlternativas(e);
        exigir("oracle.jdbc.OracleDriver".equals(valor(e,"spring.datasource.driver-class-name")),"DRIVER_ALTERNATIVO");
        exigir("none".equals(valor(e,"spring.jpa.hibernate.ddl-auto"))&&"false".equals(valor(e,"spring.jpa.generate-ddl"))&&"never".equals(valor(e,"spring.sql.init.mode")),"DDL_AUTOMATICO");
        exigir(!valor(e,"spring.datasource.password").isBlank(),"CLAVE_VACIA");
        exigir("4".equals(valor(e,"spring.datasource.hikari.maximum-pool-size")),"POOL_MAXIMO");
        if("self-managed".equals(m)) {
            exigir(!valor(e,"c01.demo.server-host").isBlank(),"HOST_LOCAL_REQUERIDO");
            for(var v:GESTIONADAS.entrySet()) exigir(valor(e,v.getKey()).isBlank()&&valor(e,v.getValue()).isBlank(),"MODO_LOCAL_CON_CONFIG_GESTIONADA");
            exigir(!valor(e,"spring.datasource.url").toLowerCase(Locale.ROOT).contains("oraclecloud.com"),"MODO_LOCAL_ENDPOINT_GESTIONADO");
            exigir("3000".equals(valor(e,"spring.datasource.hikari.connection-timeout")),"POOL_LOCAL_TIMEOUT");
            String min=valor(e,"spring.datasource.hikari.minimum-idle");exigir(min.isBlank()||"4".equals(min),"POOL_LOCAL_MINIMO");
            return;
        }
        exigir(valor(e,"c01.demo.server-host").isBlank()&&valor(e,"DEMO_SERVER_HOST").isBlank(),"HOST_FISICO_NO_CONTRACTUAL");
        directo(e,"c01.demo.db-mode","DEMO_DB_MODE");
        directo(e,"spring.datasource.url","DEMO_DB_URL");directo(e,"spring.datasource.username","DEMO_DB_USER");directo(e,"spring.datasource.password","DEMO_DB_PASSWORD");
        directo(e,"c01.demo.db-name","DEMO_DB_UNIQUE_NAME");directo(e,"c01.demo.pdb","DEMO_PDB");
        for(var v:GESTIONADAS.entrySet()) directo(e,v.getKey(),v.getValue());
        String min=valor(e,"spring.datasource.hikari.minimum-idle");exigir(min.isBlank()||"1".equals(min),"POOL_MINIMO");
        directo(e,"spring.datasource.hikari.connection-timeout","DEMO_POOL_TIMEOUT_MS");timeout(e);
        try { ConexionAutonomous.exigirEntorno();exigir(ConexionAutonomous.urlVerificada(contrato(e)).equals(valor(e,"spring.datasource.url")),"URL_NO_CANONICA"); }
        catch(Exception ex) { throw new IllegalStateException("CONFIG_AUTONOMOUS_NO_CONFORME"); }
    }
    /** Runs after configuration bean definitions are registered and before non-lazy singletons. */
    @Bean static BeanFactoryPostProcessor validarDestinoAntesDeConectar(Environment e) {
        return bf -> {
            validarEntorno(e);
            if(Arrays.asList(e.getActiveProfiles()).contains("public-demo")) {
                String[] ds=bf.getBeanNamesForType(DataSource.class,false,false);
                exigir(ds.length==1&&"dataSource".equals(ds[0]),"DATASOURCE_NO_UNICO");
            }
        };
    }
    @Bean(name="dataSource",destroyMethod="close")
    @Profile("public-demo")
    HikariDataSource dataSource(Environment e) {
        validarEntorno(e);
        if("self-managed".equals(modo(e))) return poolLocal(e);
        char[] jks=valor(e,"c01.demo.wallet-password").toCharArray();
        char[] clave=valor(e,"spring.datasource.password").toCharArray();
        try {
            ConexionAutonomous fabrica=new ConexionAutonomous(contrato(e),valor(e,"spring.datasource.url"),jks);
            // The connection factory receives no externally bound Hikari or driver properties.
            final String clavePrivada=new String(clave);
            AbstractDataSource fisico=new AbstractDataSource() {
                @Override public Connection getConnection() throws SQLException {
                    char[] p=clavePrivada.toCharArray();try{return fabrica.abrir(ConexionAutonomous.USUARIO,p,true,false);}finally{Arrays.fill(p,'\0');}
                }
                @Override public Connection getConnection(String u,String p)throws SQLException {throw new SQLException("CREDENCIALES_ALTERNATIVAS_RECHAZADAS");}
            };
            return pool(fisico,1,timeout(e));
        }catch(Exception ex){throw new IllegalStateException("STOP_DATASOURCE_AUTONOMOUS");}
        finally{Arrays.fill(jks,'\0');Arrays.fill(clave,'\0');}
    }
    static HikariDataSource pool(DataSource fisico,int min,long espera){
        HikariConfig cfg=new HikariConfig();cfg.setPoolName("ConciliaYC-DEMO");cfg.setDataSource(fisico);cfg.setMaximumPoolSize(4);cfg.setMinimumIdle(min);cfg.setConnectionTimeout(espera);cfg.setInitializationFailTimeout(1);cfg.setAutoCommit(true);
        return new HikariDataSource(cfg);
    }
    private HikariDataSource poolLocal(Environment e) {
        try {
            Driver driver=(Driver)Class.forName("oracle.jdbc.OracleDriver").getDeclaredConstructor().newInstance();
            String url=valor(e,"spring.datasource.url"),clave=valor(e,"spring.datasource.password"),db=valor(e,"c01.demo.db-name"),pdb=valor(e,"c01.demo.pdb"),host=valor(e,"c01.demo.server-host");
            AbstractDataSource fisico=new AbstractDataSource(){
                @Override public Connection getConnection()throws SQLException {
                    Properties p=new Properties();p.setProperty("user",ConexionAutonomous.USUARIO);p.setProperty("password",clave);
                    try{return ConexionAutonomous.entregarLocal(driver.connect(url,p),db,pdb,host);}catch(Exception ex){throw ConexionAutonomous.segura(ex,"JDBC_LOCAL_STOP");}finally{p.clear();}
                }
                @Override public Connection getConnection(String u,String p)throws SQLException {throw new SQLException("CREDENCIALES_ALTERNATIVAS_RECHAZADAS");}
            };
            return pool(fisico,4,3000);
        }catch(Exception ex){throw new IllegalStateException("STOP_DATASOURCE_LOCAL");}
    }
}
