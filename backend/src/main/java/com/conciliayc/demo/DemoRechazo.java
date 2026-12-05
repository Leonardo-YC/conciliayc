package com.conciliayc.demo;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.Map;

/** Solo códigos definidos explícitamente como rechazos antes de crear. */
public final class DemoRechazo extends RuntimeException {
    private final int estado;
    private final String codigo;
    public DemoRechazo(int estado, String codigo, String mensaje) {
        super(mensaje); this.estado = estado; this.codigo = codigo;
    }
    public int estado() { return estado; }
    public String codigo() { return codigo; }
    public Map<String, Object> cuerpo() {
        return Map.of("codigo", codigo, "mensaje", getMessage(), "fecha", Instant.now().toString(),
                "traceId", UUID.randomUUID().toString(), "detalles", List.of());
    }
    static DemoRechazo noEncontrada() { return new DemoRechazo(404, "HTTP_CONCILIACION_NO_ENCONTRADA", "No se encontró la conciliación solicitada."); }
    static DemoRechazo incierto() { return new DemoRechazo(503, "DEMO_NO_CONFIRMADA", "No se pudo confirmar el resultado de la operación."); }
    static DemoRechazo cuota() { return new DemoRechazo(429, "DEMO_CUOTA", "Límite temporal de la demostración alcanzado. Intente más tarde."); }
    static DemoRechazo ocupada() { return new DemoRechazo(429, "DEMO_OCUPADA", "La demostración está ocupada. Intente más tarde."); }
}
