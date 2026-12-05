package com.conciliayc.demo;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DemoFiltroTest {
    private static final String ORIGEN="https://demo.example.invalid";
    private static final String KEY="b5d0a2c1-1234-4abc-8def-0123456789ab";
    private DemoSesion sesion;
    private DemoDestino destino;
    private DemoPersistencia persistencia;
    private DemoFiltro filtro;
    @BeforeEach void preparar() {
        sesion=new DemoSesion("a1".repeat(32),ORIGEN); // material exclusivamente sintético de prueba
        destino=mock(DemoDestino.class); when(destino.listo()).thenReturn(true); when(destino.escriturasHabilitadas()).thenReturn(true);
        persistencia=mock(DemoPersistencia.class);
        filtro=new DemoFiltro(destino,sesion,persistencia,mock(DemoRetencion.class));
    }
    private MockHttpServletRequest req(String metodo,String ruta,String token) {
        var r=new MockHttpServletRequest(metodo,ruta); r.setRemoteAddr("127.0.0.1");
        r.addHeader("X-C01-Proto","https"); r.addHeader("X-C01-Client-IP","192.0.2.1");
        if (token!=null) r.setCookies(new Cookie(DemoSesion.COOKIE,token));
        return r;
    }
    private MockHttpServletResponse invocar(MockHttpServletRequest r,MockFilterChain cadena) throws Exception {
        var res=new MockHttpServletResponse(); filtro.doFilter(r,res,cadena); return res;
    }
    @Test void firmaCookieYCsrfNoIntercambiables() {
        String a=sesion.emitir(),b=sesion.emitir(); assertNotEquals(a,b); assertTrue(sesion.valida(a));
        assertFalse(sesion.valida((a.charAt(0)=='0'?"1":"0")+a.substring(1)));
        assertTrue(sesion.csrfValido(a,ORIGEN,sesion.csrf(a)));
        assertFalse(sesion.csrfValido(b,ORIGEN,sesion.csrf(a)));
        assertFalse(sesion.csrfValido(a,"https://otro.example.invalid",sesion.csrf(a)));
        String cookie=sesion.cookie(a).toString(); assertTrue(cookie.contains("Secure")); assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("SameSite=Strict")); assertTrue(cookie.contains("Path=/"));
    }
    @Test void ambosGetRechazanPropiedadAjenaCon404() throws Exception {
        String a=sesion.emitir(),b=sesion.emitir();
        when(persistencia.pertenece(sesion.propietario(a),61)).thenReturn(true);
        for(String ruta:new String[]{"/api/v1/conciliaciones/61","/api/v1/conciliaciones/61/resultados"}) {
            var ajena=new MockFilterChain(); assertEquals(404,invocar(req("GET",ruta,b),ajena).getStatus()); assertNull(ajena.getRequest());
            var propia=new MockFilterChain(); assertEquals(200,invocar(req("GET",ruta,a),propia).getStatus()); assertNotNull(propia.getRequest());
        }
    }
    @Test void csrfYModoCerradoImpidenLlegarAlController() throws Exception {
        String a=sesion.emitir(); var r=req("POST","/api/v1/conciliaciones",a); r.addHeader("Origin",ORIGEN); r.addHeader("X-C01-Intencion",KEY);
        var cadena=new MockFilterChain(); assertEquals(403,invocar(r,cadena).getStatus()); assertNull(cadena.getRequest());
        when(destino.escriturasHabilitadas()).thenReturn(false);
        var s=req("GET","/api/v1/demo/session",null); s.addHeader("X-C01-Session","1");
        var otra=new MockFilterChain(); assertEquals(503,invocar(s,otra).getStatus()); assertNull(otra.getRequest());
        verifyNoInteractions(persistencia);
    }
    @Test void postLegitimoYRutaNoPermitida() throws Exception {
        String a=sesion.emitir(); var r=req("POST","/api/v1/conciliaciones",a);
        r.addHeader("Origin",ORIGEN); r.addHeader("X-C01-Intencion",KEY); r.addHeader("X-C01-CSRF",sesion.csrf(a));
        var cadena=new MockFilterChain(); assertEquals(200,invocar(r,cadena).getStatus()); assertNotNull(cadena.getRequest());
        assertEquals(sesion.propietario(a),r.getAttribute(DemoSesion.SESION));
        var fuera=new MockFilterChain(); assertEquals(404,invocar(req("GET","/v3/api-docs",a),fuera).getStatus()); assertNull(fuera.getRequest());
    }
    @Test void noAceptaClienteDirectoNiBootstrapSinCabecera() throws Exception {
        var r=req("GET","/api/v1/demo/session",null); r.setRemoteAddr("192.0.2.1"); r.addHeader("X-C01-Session","1");
        var cadena=new MockFilterChain(); assertEquals(404,invocar(r,cadena).getStatus()); assertNull(cadena.getRequest());
        var otra=new MockFilterChain(); assertEquals(404,invocar(req("GET","/api/v1/demo/session",null),otra).getStatus()); assertNull(otra.getRequest());
    }
}
