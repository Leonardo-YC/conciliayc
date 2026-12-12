package com.conciliayc.demo;

import com.conciliayc.api.dto.CrearConciliacionResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import java.io.IOException;
import java.net.URI;
import java.util.Map;

@RestController
@Profile("public-demo")
@RequestMapping("/api/v1")
public class DemoController {
    private final DemoSesion sesiones;
    private final DemoPersistencia persistencia;
    public DemoController(DemoSesion sesiones, DemoPersistencia persistencia) { this.sesiones=sesiones; this.persistencia=persistencia; }
    @GetMapping("/demo/session")
    public ResponseEntity<Map<String,String>> sesion(HttpServletRequest req) {
        String token = sesiones.leer(req);
        if (token != null) return ResponseEntity.ok(Map.of("csrf",sesiones.csrf(token)));
        token = sesiones.emitir();
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE,sesiones.cookie(token).toString()).body(Map.of("csrf",sesiones.csrf(token)));
    }
    @PostMapping(value="/conciliaciones",consumes=MediaType.MULTIPART_FORM_DATA_VALUE,produces=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CrearConciliacionResponse> crear(@RequestParam("archivoA") MultipartFile a,@RequestParam("archivoB") MultipartFile b,
          @RequestHeader("X-C01-Intencion") String intencion, MultipartHttpServletRequest req) throws IOException {
        if (req.getMultiFileMap().size()!=2 || req.getFiles("archivoA").size()!=1 || req.getFiles("archivoB").size()!=1 || !req.getParameterMap().isEmpty() || a.getSize()!=244 || b.getSize()!=210)
            throw new DemoRechazo(422,"DEMO_ARCHIVOS","Solo se admiten los dos CSV oficiales en sus roles A y B.");
        var respuesta=persistencia.crear((String)req.getAttribute(DemoSesion.SESION),(String)req.getAttribute(DemoSesion.IP),intencion,a.getBytes(),b.getBytes());
        return ResponseEntity.created(URI.create("/api/v1/conciliaciones/"+respuesta.id())).body(respuesta);
    }
    @GetMapping("/demo/intenciones/{clave}")
    public Map<String,String> recuperar(@PathVariable("clave") String clave,HttpServletRequest req) {
        return Map.of("id",persistencia.recuperar((String)req.getAttribute(DemoSesion.SESION),clave));
    }
    @ExceptionHandler(DemoRechazo.class)
    public ResponseEntity<Map<String,Object>> rechazo(DemoRechazo e) {
        var respuesta = ResponseEntity.status(e.estado()).contentType(MediaType.APPLICATION_JSON);
        if (e.estado() == 429) respuesta.header(HttpHeaders.RETRY_AFTER, "60");
        return respuesta.body(e.cuerpo());
    }
    @ExceptionHandler({org.springframework.web.multipart.MultipartException.class, org.springframework.web.multipart.support.MissingServletRequestPartException.class})
    public ResponseEntity<Map<String,Object>> multipart(Exception e) {
        return rechazo(new DemoRechazo(422,"DEMO_ARCHIVOS","Solo se admiten los dos CSV oficiales en sus roles A y B."));
    }
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String,Object>> inesperado(Exception e) { return rechazo(DemoRechazo.incierto()); }
}
