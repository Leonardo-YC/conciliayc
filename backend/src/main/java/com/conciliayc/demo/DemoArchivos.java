package com.conciliayc.demo;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** SHA-256 de los recursos oficiales UTF-8 sin BOM, LF y LF final (DOC-01 A.6). */
public final class DemoArchivos {
    public static final String NOMBRE_A = "entregas-almacen.csv";
    public static final String NOMBRE_B = "entregas-distribucion.csv";
    public static final String HASH_A = "1a64fb69d64299b4d156bdd3a9197e2b61650c1f40261158f215c2534973f129";
    public static final String HASH_B = "b18f7fd2cab7941d6ef2fd4aa19838cfedf62f895a9d9d69b511f3ee848e3ac8";
    private DemoArchivos() {}
    public static void exigir(byte[] a, byte[] b) {
        if (a == null || b == null || a.length != 244 || b.length != 210 || !HASH_A.equals(sha(a)) || !HASH_B.equals(sha(b)))
            throw new DemoRechazo(422, "DEMO_ARCHIVOS", "Solo se admiten los dos CSV oficiales en sus roles A y B.");
    }
    static String sha(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException("SHA-256 no disponible."); }
    }
}
