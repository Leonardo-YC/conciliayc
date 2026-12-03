package com.conciliayc.application;

import com.conciliayc.domain.model.TipoResultado;
import com.conciliayc.persistence.entity.ConciliacionEntity;
import com.conciliayc.persistence.entity.RegistroEntity;
import com.conciliayc.persistence.entity.ResultadoEntity;
import com.conciliayc.persistence.repository.ConciliacionJpaRepository;
import com.conciliayc.persistence.repository.ResultadoJpaRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class ServicioConsultaConciliacion {

    private static final int TAMANIO_PREDETERMINADO = 20;
    private static final int TAMANIO_MAXIMO = 100;
    private static final long MAXIMO_RESULTADOS_CONTRACTUAL = 2_000L;

    private final ConciliacionJpaRepository conciliacionRepository;
    private final ResultadoJpaRepository resultadoRepository;

    public ServicioConsultaConciliacion(
            ConciliacionJpaRepository conciliacionRepository,
            ResultadoJpaRepository resultadoRepository
    ) {
        this.conciliacionRepository = Objects.requireNonNull(
                conciliacionRepository, "conciliacionRepository"
        );

        this.resultadoRepository = Objects.requireNonNull(
                resultadoRepository, "resultadoRepository"
        );
    }

    public DetalleConciliacionLectura obtenerConciliacion(long id) {
        validarId(id);

        ConciliacionEntity entidad = conciliacionRepository
                .findById(id)
                .orElseThrow(() -> noEncontrada(id));

        EnumMap<TipoResultado, Long> conteos = conteosVacios();

        List<Object[]> agrupados =
                resultadoRepository.contarPorTipo(id);

        for (Object[] fila : agrupados) {

            String codigoTipo = (String) fila[0];
            Number cantidad = (Number) fila[1];

            TipoResultado tipo = TipoResultado.valueOf(codigoTipo);

            conteos.put(tipo, cantidad.longValue());
        }

        long total = conteos.values()
                .stream()
                .mapToLong(Long::longValue)
                .sum();

        return new DetalleConciliacionLectura(
                entidad.getId(),
                entidad.getCreadaEn(),
                entidad.getNombreA(),
                entidad.getNombreB(),
                entidad.getHashA(),
                entidad.getHashB(),
                entidad.getFilasA(),
                entidad.getFilasB(),
                entidad.getVersionReglas(),
                total,
                conteos
        );
    }

    public PaginaResultadosLectura consultarResultados(
            long id,
            TipoResultado tipo,
            Integer pagina,
            Integer tamanio
    ) {
        validarId(id);

        int paginaSolicitada = pagina == null ? 0 : pagina;
        int tamanioSolicitado = tamanio == null
                ? TAMANIO_PREDETERMINADO
                : tamanio;

        if (paginaSolicitada < 0) {
            throw new IllegalArgumentException(
                    "La pagina no puede ser negativa"
            );
        }

        if (
                tamanioSolicitado < 1
                || tamanioSolicitado > TAMANIO_MAXIMO
        ) {
            throw new IllegalArgumentException(
                    "El tamanio debe estar entre 1 y 100"
            );
        }

        if (!conciliacionRepository.existsById(id)) {
            throw noEncontrada(id);
        }

        long desplazamiento = (long) paginaSolicitada * tamanioSolicitado;
        if (desplazamiento > Integer.MAX_VALUE) {
            return consultarPaginaExtrema(
                    id, tipo, paginaSolicitada, tamanioSolicitado,
                    desplazamiento
            );
        }

        String codigoTipo = tipo == null ? null : tipo.name();

        Page<Object[]> paginaJPA =
                resultadoRepository.consultarPagina(
                        id,
                        codigoTipo,
                        PageRequest.of(
                                paginaSolicitada,
                                tamanioSolicitado
                        )
                );

        List<ResultadoConciliacionLectura> items =
                new ArrayList<>(paginaJPA.getNumberOfElements());

        for (Object[] fila : paginaJPA.getContent()) {
            items.add(mapearResultado(fila));
        }

        return new PaginaResultadosLectura(
                items,
                paginaSolicitada,
                tamanioSolicitado,
                paginaJPA.getTotalElements(),
                paginaJPA.getTotalPages()
        );
    }

    private PaginaResultadosLectura consultarPaginaExtrema(
            long id,
            TipoResultado tipo,
            int pagina,
            int tamanio,
            long desplazamiento
    ) {
        EnumMap<TipoResultado, Long> conteos =
                new EnumMap<>(TipoResultado.class);
        long totalGeneral = 0L;

        for (Object[] fila : resultadoRepository.contarPorTipo(id)) {
            if (fila == null || fila.length != 2
                    || !(fila[0] instanceof String codigo)
                    || !(fila[1] instanceof Long cantidad)
                    || cantidad <= 0L
                    || cantidad > MAXIMO_RESULTADOS_CONTRACTUAL) {
                throw new IllegalStateException("Conteo JPA inesperado");
            }

            TipoResultado categoria;
            try {
                categoria = TipoResultado.valueOf(codigo);
            } catch (IllegalArgumentException ex) {
                throw new IllegalStateException("Categoria JPA inesperada", ex);
            }
            if (conteos.putIfAbsent(categoria, cantidad) != null) {
                throw new IllegalStateException("Categoria JPA duplicada");
            }
            totalGeneral = Math.addExact(totalGeneral, cantidad);
            if (totalGeneral > MAXIMO_RESULTADOS_CONTRACTUAL) {
                throw new IllegalStateException("Conteo excede el limite contractual");
            }
        }

        long total = tipo == null ? totalGeneral : conteos.getOrDefault(tipo, 0L);
        if (desplazamiento < total) {
            throw new IllegalStateException("Desplazamiento no representable con resultados");
        }
        long paginas = total / tamanio + (total % tamanio == 0 ? 0 : 1);
        return new PaginaResultadosLectura(
                List.of(), pagina, tamanio, total, Math.toIntExact(paginas)
        );
    }

    private static ResultadoConciliacionLectura mapearResultado(
            Object[] fila
    ) {
        if (fila == null || fila.length != 3) {
            throw new IllegalStateException(
                    "Proyeccion JPA de resultado inesperada"
            );
        }

        ResultadoEntity resultado = (ResultadoEntity) fila[0];
        RegistroEntity registroA = (RegistroEntity) fila[1];
        RegistroEntity registroB = (RegistroEntity) fila[2];

        if (resultado == null) {
            throw new IllegalStateException(
                    "El resultado recuperado es nulo"
            );
        }

        ResultadoConciliacionLectura.RegistroLectura a =
                mapearRegistro(registroA);

        ResultadoConciliacionLectura.RegistroLectura b =
                mapearRegistro(registroB);

        String referencia = a != null
                ? a.referenciaEnvio()
                : b == null ? null : b.referenciaEnvio();

        Integer filaA = a == null ? null : a.numeroLinea();
        Integer filaB = b == null ? null : b.numeroLinea();

        return new ResultadoConciliacionLectura(
                resultado.getId(),
                TipoResultado.valueOf(resultado.getTipo()),
                referencia,
                filaA,
                filaB,
                resultado.getCamposDiferentes(),
                resultado.getMotivo(),
                a,
                b
        );
    }

    private static ResultadoConciliacionLectura.RegistroLectura
    mapearRegistro(RegistroEntity entidad) {

        if (entidad == null) {
            return null;
        }

        return new ResultadoConciliacionLectura.RegistroLectura(
                entidad.getId(),
                entidad.getFuente(),
                entidad.getNumeroLinea(),
                entidad.getTextoOriginal(),
                entidad.getReferenciaEnvio(),
                entidad.getFechaRegistro(),
                entidad.getUnidades(),
                entidad.getEstado(),
                entidad.getValido(),
                entidad.getErrorCodigo()
        );
    }

    private static EnumMap<TipoResultado, Long> conteosVacios() {
        EnumMap<TipoResultado, Long> conteos =
                new EnumMap<>(TipoResultado.class);

        for (TipoResultado tipo : TipoResultado.values()) {
            conteos.put(tipo, 0L);
        }

        return conteos;
    }

    private static void validarId(long id) {
        if (id <= 0) {
            throw new IllegalArgumentException(
                    "El ID debe ser positivo"
            );
        }
    }

    private static NoSuchElementException noEncontrada(long id) {
        return new NoSuchElementException(
                "Conciliacion no encontrada: " + id
        );
    }
}
