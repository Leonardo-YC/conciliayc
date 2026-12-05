package com.conciliayc.api;

import com.conciliayc.api.dto.CrearConciliacionResponse;
import com.conciliayc.api.dto.DetalleConciliacionResponse;
import com.conciliayc.api.dto.PaginaResultadosResponse;
import com.conciliayc.api.dto.ResultadoConciliacionResponse;
import com.conciliayc.application.DetalleConciliacionLectura;
import com.conciliayc.application.PaginaResultadosLectura;
import com.conciliayc.application.ResumenConciliacionPersistida;
import com.conciliayc.application.ResultadoConciliacionLectura;
import com.conciliayc.domain.model.TipoResultado;

import org.springframework.stereotype.Component;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
public class ConciliacionResponseMapper {

    // ======================================================
    // E07.3 - API-01: RESPUESTA DE CREACION
    // ======================================================

    public CrearConciliacionResponse mapear(
            ResumenConciliacionPersistida resumen,
            String versionReglas
    ) {
        Objects.requireNonNull(resumen, "resumen");
        Objects.requireNonNull(versionReglas, "versionReglas");

        Map<String, Long> conteos = new LinkedHashMap<>();

        for (TipoResultado tipo : TipoResultado.values()) {
            Long cantidad = resumen.cantidadesPorTipo().get(tipo);

            if (cantidad == null || cantidad < 0) {
                throw new IllegalStateException(
                        "Resumen de conciliacion inconsistente"
                );
            }

            conteos.put(tipo.name(), cantidad);
        }

        return new CrearConciliacionResponse(
                resumen.id(),
                versionReglas,
                resumen.filasA(),
                resumen.filasB(),
                resumen.totalResultados(),
                conteos
        );
    }

    // ======================================================
    // E07.1 - API-02: METADATOS Y RESUMEN
    // ======================================================

    public DetalleConciliacionResponse mapear(
            DetalleConciliacionLectura detalle
    ) {
        Objects.requireNonNull(detalle, "detalle");

        String creadaEnUtc = detalle.creadaEn()
                .atOffset(ZoneOffset.UTC)
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

        Map<String, Long> conteos = new LinkedHashMap<>();

        for (TipoResultado tipo : TipoResultado.values()) {
            Long cantidad = detalle.conteos().get(tipo);

            if (cantidad == null || cantidad < 0) {
                throw new IllegalStateException(
                        "Resumen de conciliacion inconsistente"
                );
            }

            conteos.put(tipo.name(), cantidad);
        }

        return new DetalleConciliacionResponse(
                detalle.id(),
                creadaEnUtc,
                detalle.nombreA(),
                detalle.nombreB(),
                detalle.hashA(),
                detalle.hashB(),
                detalle.versionReglas(),
                detalle.filasA(),
                detalle.filasB(),
                detalle.totalResultados(),
                conteos
        );
    }

    // ======================================================
    // E07.2 - API-03: RESULTADOS PAGINADOS
    // ======================================================

    public PaginaResultadosResponse mapear(
            PaginaResultadosLectura pagina
    ) {
        Objects.requireNonNull(pagina, "pagina");

        List<ResultadoConciliacionResponse> items =
                pagina.items().stream()
                        .map(this::mapearResultado)
                        .toList();

        return new PaginaResultadosResponse(
                items,
                pagina.pagina(),
                pagina.tamanio(),
                pagina.totalElementos(),
                pagina.totalPaginas()
        );
    }

    private ResultadoConciliacionResponse mapearResultado(
            ResultadoConciliacionLectura resultado
    ) {
        Objects.requireNonNull(resultado, "resultado");

        return new ResultadoConciliacionResponse(
                resultado.tipo().name(),
                resultado.referenciaEnvio(),
                resultado.filaA(),
                resultado.filaB(),
                convertirCamposDiferentes(
                        resultado.camposDiferentes()
                ),
                mapearRegistro(resultado.a()),
                mapearRegistro(resultado.b()),
                resultado.motivo()
        );
    }

    private ResultadoConciliacionResponse.RegistroResponse mapearRegistro(
            ResultadoConciliacionLectura.RegistroLectura registro
    ) {
        if (registro == null) {
            return null;
        }

        String fecha = registro.fechaRegistro() == null
                ? null
                : registro.fechaRegistro().toString();

        boolean invalido = "N".equals(registro.valido());

        String codigoError = invalido
                ? registro.codigoError()
                : null;

        String textoOriginal = invalido
                ? fragmentoOriginal(registro.textoOriginal())
                : null;

        return new ResultadoConciliacionResponse.RegistroResponse(
                registro.numeroLinea(),
                fecha,
                registro.unidades(),
                registro.estado(),
                codigoError,
                textoOriginal
        );
    }

    private List<String> convertirCamposDiferentes(
            String camposAlmacenados
    ) {
        if (camposAlmacenados == null) {
            return null;
        }

        if (camposAlmacenados.isEmpty()) {
            return List.of();
        }

        return List.of(camposAlmacenados.split(",", -1));
    }

    private String fragmentoOriginal(String original) {
        if (original == null) {
            return null;
        }

        final int maximoPuntosCodigo = 160;

        int cantidad = original.codePointCount(
                0,
                original.length()
        );

        if (cantidad <= maximoPuntosCodigo) {
            return original;
        }

        int indiceFinal = original.offsetByCodePoints(
                0,
                maximoPuntosCodigo
        );

        return original.substring(0, indiceFinal);
    }
}
