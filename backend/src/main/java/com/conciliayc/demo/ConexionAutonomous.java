package com.conciliayc.demo;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermission;
import java.security.*;
import java.security.cert.X509Certificate;
import java.sql.*;
import java.util.*;
import java.util.regex.Pattern;

/** Configuración cerrada de Autonomous. Sin dependencias Spring ni Oracle en compilación. */
public final class ConexionAutonomous {
    public static final String USUARIO = "CONCILIAYC_DEMO";
    public static final String MARCA = "C01_DEMO_V1";
    public static final List<String> ARCHIVOS = List.of("tnsnames.ora", "keystore.jks", "truststore.jks");
    private final Contrato contrato;
    private final String url, claveJks;
    private final Driver driver;
    public record Identidad(String db, String pdb, String nombre, String servicio) {
        public Identidad {
            exigir(token(db) && token(pdb) && token(nombre) && dns(servicio) && !"CDB$ROOT".equalsIgnoreCase(pdb), "IDENTIDAD_CONFIG");
        }
    }
    public record Contrato(Identidad identidad, String host, String alias, Path wallet, String tnsHash, String keyHash, String trustHash) {
        public Contrato {
            Objects.requireNonNull(identidad);
            exigir(dns(host) && alias != null && alias.matches("[A-Za-z0-9_]{1,128}") && wallet != null && wallet.isAbsolute() && wallet.normalize().equals(wallet), "CONTRATO_CONFIG");
            for (String h : new String[]{tnsHash,keyHash,trustHash}) exigir(h != null && h.matches("[A-Fa-f0-9]{64}"), "WALLET_HASH_CONFIG");
        }
        public List<String> hashes() { return List.of(tnsHash,keyHash,trustHash); }
    }
    public static void exigir(boolean b,String codigo) { if (!b) throw new IllegalStateException(codigo); }
    static boolean token(String x) { return x != null && x.matches("[A-Za-z0-9_$#]{1,128}"); }
    static boolean dns(String x) { return x != null && x.length() <= 253 && x.matches("[A-Za-z0-9_]+(?:[A-Za-z0-9_-]*[A-Za-z0-9_])?(?:\\.[A-Za-z0-9_](?:[A-Za-z0-9_-]*[A-Za-z0-9_])?)+"); }
    static boolean igual(String a,String b) { return a != null && b != null && a.equalsIgnoreCase(b); }
    record Nodo(String clave, String valor, List<Nodo> hijos) {
        Nodo uno(String k) {
            var encontrados = hijos.stream().filter(n -> n.clave.equalsIgnoreCase(k)).toList();
            if (encontrados.size() != 1) throw new IllegalArgumentException("DESCRIPTOR_CAMPO");
            return encontrados.get(0);
        }
        void solo(String... nombres) {
            var permitidos = Set.of(nombres);
            var vistos = new HashSet<String>();
            for (Nodo n : hijos) if (!permitidos.contains(n.clave.toLowerCase(Locale.ROOT)) || !vistos.add(n.clave.toLowerCase(Locale.ROOT))) throw new IllegalArgumentException("DESCRIPTOR_ESTRUCTURA");
        }
        String dato(String k) { var n=uno(k); if(!n.hijos.isEmpty() || n.valor==null) throw new IllegalArgumentException("DESCRIPTOR_VALOR"); return n.valor; }
    }
    static final class Parser {
        final String s; int i;
        Parser(String s,int i){this.s=s;this.i=i;}
        void ws(){while(i<s.length()&&Character.isWhitespace(s.charAt(i)))i++;}
        void tomar(char c){ws();if(i>=s.length()||s.charAt(i++)!=c)throw new IllegalArgumentException("DESCRIPTOR_SINTAXIS");}
        Nodo nodo(int depth){
            if(depth>12)throw new IllegalArgumentException("DESCRIPTOR_PROFUNDIDAD");
            tomar('(');ws();int start=i;while(i<s.length()&&(Character.isLetterOrDigit(s.charAt(i))||s.charAt(i)=='_'))i++;
            String k=s.substring(start,i);if(k.isEmpty())throw new IllegalArgumentException("DESCRIPTOR_CLAVE");tomar('=');ws();
            List<Nodo> a=new ArrayList<>();String v=null;
            if(i<s.length()&&s.charAt(i)=='('){while(i<s.length()&&s.charAt(i)=='('){a.add(nodo(depth+1));ws();}}
            else {start=i; boolean quote=false;while(i<s.length()){char c=s.charAt(i);if(c=='"')quote=!quote;if(c==')'&&!quote)break;i++;}v=s.substring(start,i).trim();if(v.isEmpty()||quote)throw new IllegalArgumentException("DESCRIPTOR_VALOR");}
            tomar(')');return new Nodo(k,v,List.copyOf(a));
        }
    }

    /** Exact alias and single endpoint; preserve explicit certificate DN if present, never retries. */
    public static String descriptor(String texto, Contrato contrato) {
        exigir(texto.length() <= 262144,"TNS_TAMANO");
        var m=Pattern.compile("(?im)^\\s*"+Pattern.quote(contrato.alias())+"\\s*=\\s*(?=\\()").matcher(texto);
        exigir(m.find(),"ALIAS_AUSENTE"); int inicio=m.end(); exigir(!m.find(),"ALIAS_DUPLICADO");
        Parser parser=new Parser(texto,inicio); Nodo d=parser.nodo(0);
        exigir(d.clave.equalsIgnoreCase("description"),"DESCRIPTOR_TIPO");
        // Only the known fields from the Oracle wallet; no address lists, failover or extra security options.
        d.solo("retry_count","retry_delay","address","connect_data","security","connect_timeout","transport_connect_timeout");
        Nodo a=d.uno("address"), c=d.uno("connect_data"), s=d.uno("security");
        a.solo("protocol","port","host"); c.solo("service_name"); s.solo("ssl_server_dn_match","ssl_server_cert_dn");
        String host=a.dato("host"), servicio=c.dato("service_name");
        exigir(igual(host,contrato.host()) && igual(servicio,contrato.identidad().servicio()),"TNS_DESTINO");
        exigir(igual(a.dato("protocol"),"tcps") && "1522".equals(a.dato("port")) && igual(s.dato("ssl_server_dn_match"),"yes"),"TNS_MTLS");
        String dn="";
        if(s.hijos.stream().anyMatch(n->n.clave.equalsIgnoreCase("ssl_server_cert_dn"))) {
            String raw=s.dato("ssl_server_cert_dn");
            exigir(raw.matches("\"[A-Za-z0-9 ,.=:_@/+-]{1,512}\""),"TNS_DN");
            dn="(ssl_server_cert_dn="+raw+")";
        }
        return "jdbc:oracle:thin:@(description=(retry_count=0)(transport_connect_timeout=10)(connect_timeout=15)(address=(protocol=tcps)(port=1522)(host="+host+"))(connect_data=(service_name="+servicio+"))(security=(ssl_server_dn_match=yes)"+dn+"))";
    }
    public static String sha(Path path) throws Exception {
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        try(var in=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)) { byte[] buf=new byte[8192]; for(int n;(n=in.read(buf))!=-1;) md.update(buf,0,n); }
        return HexFormat.of().formatHex(md.digest());
    }
    public static void verificarArchivos(Contrato c) throws Exception {
        Path real=c.wallet().toRealPath(); exigir(real.equals(c.wallet()),"WALLET_RUTA");
        for(int i=0;i<ARCHIVOS.size();i++) {
            Path f=real.resolve(ARCHIVOS.get(i));
            exigir(Files.isRegularFile(f,LinkOption.NOFOLLOW_LINKS) && Files.size(f)>0 && Files.size(f)<=4194304 && igual(sha(f),c.hashes().get(i)),"WALLET_IDENTIDAD");
        }
    }
    /** On the authorized Linux runtime, private files must not be mutable by the service account. */
    static void verificarPrivacidad(Contrato c) throws Exception {
        exigir(Files.getFileStore(c.wallet()).supportsFileAttributeView("posix"),"WALLET_POSIX_REQUERIDO");
        List<Path> paths=new ArrayList<>();paths.add(c.wallet());for(String n:ARCHIVOS)paths.add(c.wallet().resolve(n));
        for(Path p:paths){
            Set<PosixFilePermission> perms=Files.getPosixFilePermissions(p,LinkOption.NOFOLLOW_LINKS);
            exigir(!perms.contains(PosixFilePermission.GROUP_WRITE)&&!perms.contains(PosixFilePermission.OTHERS_READ)&&!perms.contains(PosixFilePermission.OTHERS_WRITE)&&!perms.contains(PosixFilePermission.OTHERS_EXECUTE)&&!Files.isWritable(p),"WALLET_PERMISOS");
        }
        exigir(!Files.isWritable(c.wallet().getParent()),"WALLET_PADRE_ESCRIBIBLE");
        for(String n:List.of("ojdbc.properties","sqlnet.ora","cwallet.sso","ewallet.p12"))exigir(!Files.exists(c.wallet().resolve(n),LinkOption.NOFOLLOW_LINKS),"WALLET_CONFIG_ALTERNATIVA");
    }
    public static String urlVerificada(Contrato c) throws Exception {
        verificarArchivos(c);
        return descriptor(Files.readString(c.wallet().resolve("tnsnames.ora"),StandardCharsets.UTF_8),c);
    }
    static void comprobarJks(Path path,char[] pass,boolean privada)throws Exception {
        KeyStore ks=KeyStore.getInstance("JKS"); try(var in=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)){ks.load(in,pass);}
        boolean ok=false;
        for(var e=ks.aliases();e.hasMoreElements();) {
            String a=e.nextElement();
            if(privada && ks.isKeyEntry(a) && ks.getKey(a,pass) instanceof PrivateKey) {
                var chain=ks.getCertificateChain(a); if(chain!=null && chain.length>0 && chain[0] instanceof X509Certificate x){x.checkValidity();ok=true;}
            } else if(!privada && ks.isCertificateEntry(a) && ks.getCertificate(a) instanceof X509Certificate) ok=true;
        }
        exigir(ok,"JKS_CONTENIDO");
    }
    /** No system-level overrides of JDBC, TLS or external TNS configuration are accepted. */
    public static void exigirEntorno() {
        for(String k:System.getProperties().stringPropertyNames()) {
            String l=k.toLowerCase(Locale.ROOT);
            exigir(!l.startsWith("oracle.") && !l.startsWith("javax.net.ssl.") && !l.startsWith("jdk.tls.") && !l.equals("java.security.properties") && !l.equals("java.security.debug"),"JVM_CONFIG_ALTERNATIVA");
        }
        for(String k:List.of("TNS_ADMIN","ORACLE_HOME","ORACLE_WALLET_LOCATION","JAVA_TOOL_OPTIONS","JDK_JAVA_OPTIONS","_JAVA_OPTIONS"))
            exigir(System.getenv(k)==null || System.getenv(k).isBlank(),"ENTORNO_CONFIG_ALTERNATIVA");
        for(String prop:List.of("user.dir","user.home")){
            String dir=System.getProperty(prop);if(dir!=null)for(String n:List.of("ojdbc.properties","sqlnet.ora"))
                exigir(!Files.exists(Path.of(dir).resolve(n),LinkOption.NOFOLLOW_LINKS),"CONFIG_JDBC_AMBIENTE");
        }
    }
    public ConexionAutonomous(Contrato c,String urlEsperada,char[] pass) throws Exception {
        exigirEntorno(); contrato=c; url=urlVerificada(c);verificarPrivacidad(c);
        exigir(url.equals(urlEsperada),"URL_NO_CANONICA");
        exigir(pass!=null && pass.length>0,"JKS_CLAVE_VACIA");
        comprobarJks(c.wallet().resolve("keystore.jks"),pass,true); comprobarJks(c.wallet().resolve("truststore.jks"),pass,false);
        claveJks=new String(pass); // JDBC requires String; do not log or expose it.
        driver=(Driver)Class.forName("oracle.jdbc.OracleDriver").getDeclaredConstructor().newInstance();
    }
    public static final String SQL_IDENTIDAD="SELECT SYS_CONTEXT('USERENV','SESSION_USER'), SYS_CONTEXT('USERENV','CURRENT_SCHEMA'), SYS_CONTEXT('USERENV','PROXY_USER'), SYS_CONTEXT('USERENV','CON_NAME'), SYS_CONTEXT('USERENV','DB_UNIQUE_NAME'), SYS_CONTEXT('USERENV','DB_NAME'), SYS_CONTEXT('USERENV','SERVICE_NAME'), SYS_CONTEXT('USERENV','NETWORK_PROTOCOL'), SYS_CONTEXT('USERENV','AUTHENTICATION_METHOD'), SYS_CONTEXT('USERENV','ISDBA') FROM DUAL";
    public static void verificarIdentidad(Connection conn,Identidad esperado,String usuario,boolean puerta) throws SQLException {
        try(Statement st=conn.createStatement()) {
            st.setQueryTimeout(30);
            try(ResultSet r=st.executeQuery(SQL_IDENTIDAD)) {
                exigir(r.next(),"IDENTIDAD_VACIA");
                exigir(usuario.equals(r.getString(1)) && usuario.equals(r.getString(2)) && r.getString(3)==null && igual(esperado.pdb(),r.getString(4)) && igual(esperado.db(),r.getString(5)) && igual(esperado.nombre(),r.getString(6)) && igual(esperado.servicio(),r.getString(7)) && igual("tcps",r.getString(8)) && igual("PASSWORD",r.getString(9)) && igual("FALSE",r.getString(10)),"IDENTIDAD_NO_CONFORME");
                exigir(!r.next(),"IDENTIDAD_MULTIPLE");
            }
            if(puerta) try(ResultSet r=st.executeQuery("SELECT MARCA FROM C01_DEMO_GATE WHERE ID=1")) {
                exigir(r.next() && MARCA.equals(r.getString(1)) && !r.next(),"PUERTA_NO_CONFORME");
            }
        }
    }
    /** Close a wrong physical connection before returning it to a caller/pool. */
    static Connection entregar(Connection conn,Identidad esperado,String usuario,boolean puerta) throws SQLException {
        try { exigir(conn!=null,"CONEXION_NULA"); verificarIdentidad(conn,esperado,usuario,puerta); return conn; }
        catch(Exception e) { if(conn!=null)try{conn.close();}catch(SQLException ignored){} throw segura(e,"DESTINO_FISICO_RECHAZADO"); }
    }
    public static final String SQL_IDENTIDAD_LOCAL="SELECT SYS_CONTEXT('USERENV','SESSION_USER'), SYS_CONTEXT('USERENV','CURRENT_SCHEMA'), SYS_CONTEXT('USERENV','CON_NAME'), SYS_CONTEXT('USERENV','DB_UNIQUE_NAME'), SYS_CONTEXT('USERENV','SERVER_HOST'), SYS_CONTEXT('USERENV','PROXY_USER') FROM DUAL";
    /** Same local identity checks, now also applied before the pool admits a physical connection. */
    static Connection entregarLocal(Connection conn,String db,String pdb,String host)throws SQLException {
        try {
            exigir(conn!=null,"CONEXION_NULA");
            try(Statement st=conn.createStatement()) {
                st.setQueryTimeout(30);
                try(ResultSet r=st.executeQuery(SQL_IDENTIDAD_LOCAL)){
                    exigir(r.next()&&USUARIO.equals(r.getString(1))&&USUARIO.equals(r.getString(2))&&igual(pdb,r.getString(3))&&igual(db,r.getString(4))&&igual(host,r.getString(5))&&r.getString(6)==null&&!r.next(),"IDENTIDAD_LOCAL_NO_CONFORME");
                }
                try(ResultSet r=st.executeQuery("SELECT MARCA FROM C01_DEMO_GATE WHERE ID=1")){
                    exigir(r.next()&&MARCA.equals(r.getString(1))&&!r.next(),"PUERTA_NO_CONFORME");
                }
            }
            return conn;
        }catch(Exception e){if(conn!=null)try{conn.close();}catch(SQLException ignored){}throw segura(e,"DESTINO_LOCAL_FISICO_RECHAZADO");}
    }
    static SQLException segura(Exception e,String mensaje) { return e instanceof SQLException s ? new SQLException(mensaje,s.getSQLState(),s.getErrorCode()) : new SQLException(mensaje); }
    public Connection abrir(String usuario,char[] clave,boolean puerta,boolean administracion) throws SQLException {
        exigir((USUARIO.equals(usuario) && (administracion || puerta)) || (administracion && "ADMIN".equals(usuario) && !puerta),"USUARIO_NO_AUTORIZADO");
        exigir(clave!=null && clave.length>0,"CLAVE_VACIA");
        Properties p=new Properties();
        try {
            verificarArchivos(contrato);verificarPrivacidad(contrato);
            p.setProperty("user",usuario);p.setProperty("password",new String(clave));
            p.setProperty("javax.net.ssl.keyStore",contrato.wallet().resolve("keystore.jks").toString());p.setProperty("javax.net.ssl.keyStoreType","JKS");p.setProperty("javax.net.ssl.keyStorePassword",claveJks);
            p.setProperty("javax.net.ssl.trustStore",contrato.wallet().resolve("truststore.jks").toString());p.setProperty("javax.net.ssl.trustStoreType","JKS");p.setProperty("javax.net.ssl.trustStorePassword",claveJks);
            p.setProperty("oracle.net.ssl_server_dn_match","true");p.setProperty("oracle.net.CONNECT_TIMEOUT","15000");
            // No socket read deadline on administrative DDL (ambiguous result must be inspected, not retried).
            if(!administracion)p.setProperty("oracle.jdbc.ReadTimeout","30000");
            return entregar(driver.connect(url,p),contrato.identidad(),usuario,puerta);
        }catch(Exception e){throw segura(e,"JDBC_AUTONOMOUS_STOP");}finally{p.clear();}
    }
}
