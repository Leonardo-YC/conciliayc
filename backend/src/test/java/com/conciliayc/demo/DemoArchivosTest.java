package com.conciliayc.demo;

import com.conciliayc.domain.csv.EntradaCsv;
import com.conciliayc.domain.csv.ValidadorFilaCsv;
import com.conciliayc.domain.conciliacion.MotorConciliacion;
import com.conciliayc.domain.model.Fuente;
import com.conciliayc.domain.model.TipoResultado;
import com.conciliayc.domain.model.CodigoErrorFila;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;

class DemoArchivosTest {
    static byte[] recurso(String nombre) throws Exception {
        Path dir=Path.of("..","frontend","public","ejemplos");
        if (!Files.isDirectory(dir)) dir=Path.of("frontend","public","ejemplos");
        return Files.readAllBytes(dir.resolve(nombre));
    }
    @Test void aceptaSoloIdentidadesExactasYRoles() throws Exception {
        byte[] a=recurso(DemoArchivos.NOMBRE_A),b=recurso(DemoArchivos.NOMBRE_B);
        assertDoesNotThrow(()->DemoArchivos.exigir(a,b));
        assertThrows(DemoRechazo.class,()->DemoArchivos.exigir(b,a));
        byte[] cambio=a.clone(); cambio[100]^=1;
        assertThrows(DemoRechazo.class,()->DemoArchivos.exigir(cambio,b));
        byte[] crlf=new String(a,StandardCharsets.UTF_8).replace("\n","\r\n").getBytes(StandardCharsets.UTF_8);
        assertThrows(DemoRechazo.class,()->DemoArchivos.exigir(crlf,b));
    }
    @Test void motorOriginalClasificaEscenarioSinOracle() throws Exception {
        byte[] a=recurso(DemoArchivos.NOMBRE_A),b=recurso(DemoArchivos.NOMBRE_B);
        var ra=ValidadorFilaCsv.validarEntrada(EntradaCsv.preparar(Fuente.A,DemoArchivos.NOMBRE_A,a));
        var rb=ValidadorFilaCsv.validarEntrada(EntradaCsv.preparar(Fuente.B,DemoArchivos.NOMBRE_B,b));
        var resultados=MotorConciliacion.conciliar(ra,rb);
        assertEquals(6,ra.size()); assertEquals(5,rb.size()); assertEquals(9,resultados.size());
        assertEquals(Map.of(TipoResultado.COINCIDENTE,1L,TipoResultado.DISCREPANTE,1L,TipoResultado.SOLO_A,1L,TipoResultado.SOLO_B,1L,
                TipoResultado.AMBIGUA_A,2L,TipoResultado.AMBIGUA_B,1L,TipoResultado.INVALIDO_A,1L,TipoResultado.INVALIDO_B,1L),
                resultados.stream().collect(Collectors.groupingBy(r->r.tipo(),Collectors.counting())));
        assertEquals(CodigoErrorFila.FECHA_INVALIDA,ra.getLast().codigoError());
        assertEquals(CodigoErrorFila.COHERENCIA_ESTADO_UNIDADES,rb.getLast().codigoError());
    }
}
