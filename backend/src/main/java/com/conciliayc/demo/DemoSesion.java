package com.conciliayc.demo;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.http.ResponseCookie;
import java.net.URI;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

@Component
@Profile("public-demo")
public class DemoSesion {
    static final String COOKIE = "__Host-c01-demo";
    static final String SESION = "c01.demo.sesion";
    static final String IP = "c01.demo.ip";
    private static final long TTL = 48 * 3600;
    private final byte[] secreto;
    private final String origen;
    private final SecureRandom random = new SecureRandom();
    public DemoSesion(@Value("${c01.demo.secret}") String secreto, @Value("${c01.demo.origin}") String origen) {
        if (!secreto.matches("[0-9a-fA-F]{64}")) throw new IllegalArgumentException("DEMO_SECRET_HEX debe ser un secreto de 32 bytes.");
        this.secreto = HexFormat.of().parseHex(secreto);
        URI uri = URI.create(origen);
        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getRawUserInfo() != null ||
                !uri.getRawPath().isEmpty() || uri.getRawQuery() != null || uri.getRawFragment() != null || uri.getPort() == 0 || uri.getPort() > 65535)
            throw new IllegalArgumentException("DEMO_ORIGIN debe ser un origen HTTPS exacto.");
        this.origen = origen;
    }
    String firmar(String finalidad, String valor) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(secreto, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal((finalidad + ":" + valor).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException("No se pudo verificar la sesión."); }
    }
    String emitir() {
        byte[] bytes = new byte[32]; random.nextBytes(bytes);
        String cuerpo = HexFormat.of().formatHex(bytes) + "." + Instant.now().plusSeconds(TTL).getEpochSecond();
        return cuerpo + "." + firmar("sesion", cuerpo);
    }
    boolean valida(String token) {
        if (token == null || !token.matches("[a-f0-9]{64}\\.[0-9]{1,12}\\.[a-f0-9]{64}")) return false;
        String[] p = token.split("\\."); long ahora = Instant.now().getEpochSecond(); long exp = Long.parseLong(p[1]);
        return exp > ahora && exp <= ahora + TTL && iguales(p[2], firmar("sesion", p[0] + "." + p[1]));
    }
    String leer(HttpServletRequest req) {
        Cookie[] cookies = req.getCookies(); String token = null;
        if (cookies != null) for (Cookie c : cookies) if (COOKIE.equals(c.getName())) {
            if (token != null) return null; token = c.getValue();
        }
        return valida(token) ? token : null;
    }
    ResponseCookie cookie(String token) {
        return ResponseCookie.from(COOKIE, token).path("/").secure(true).httpOnly(true).sameSite("Strict")
                .maxAge(Duration.ofSeconds(TTL)).build();
    }
    String propietario(String token) { return firmar("propietario", token); }
    String csrf(String token) { return firmar("csrf", token); }
    boolean csrfValido(String token, String origin, String cabecera) {
        return origen.equals(origin) && cabecera != null && cabecera.matches("[a-f0-9]{64}") && iguales(csrf(token), cabecera);
    }
    String ipConfiable(HttpServletRequest req) {
        // Solo el proxy local autorizado puede proporcionar cabeceras sobrescritas.
        try {
            if (!InetAddress.getByName(req.getRemoteAddr()).isLoopbackAddress() || !"https".equals(req.getHeader("X-C01-Proto"))) return null;
            String raw = req.getHeader("X-C01-Client-IP");
            if (raw == null || raw.length() > 45 || !raw.matches("[0-9a-fA-F:.]+") || (!raw.contains(":") && !raw.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))) return null;
            InetAddress address = InetAddress.getByName(raw);
            return firmar("ip", HexFormat.of().formatHex(address.getAddress()));
        } catch (Exception e) { return null; }
    }
    private static boolean iguales(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.US_ASCII), b.getBytes(StandardCharsets.US_ASCII));
    }
}
