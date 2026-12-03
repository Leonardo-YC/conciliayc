package com.conciliayc.application;

import com.conciliayc.domain.conciliacion.MotorConciliacion;
import com.conciliayc.domain.csv.EntradaCsv;
import com.conciliayc.domain.csv.ValidadorFilaCsv;
import com.conciliayc.domain.model.Fuente;
import com.conciliayc.domain.model.RegistroOperativo;
import com.conciliayc.domain.model.ResultadoConciliacion;
import com.conciliayc.domain.model.TipoResultado;
import com.conciliayc.persistence.entity.ConciliacionEntity;
import com.conciliayc.persistence.entity.RegistroEntity;
import com.conciliayc.persistence.entity.ResultadoEntity;
import com.conciliayc.persistence.repository.ConciliacionJpaRepository;
import com.conciliayc.persistence.repository.RegistroJpaRepository;
import com.conciliayc.persistence.repository.ResultadoJpaRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
public class ServicioConciliacion {

    private final ConciliacionJpaRepository conciliacionRepository;
    private final RegistroJpaRepository registroRepository;
    private final ResultadoJpaRepository resultadoRepository;

    public ServicioConciliacion(
            ConciliacionJpaRepository conciliacionRepository,
            RegistroJpaRepository registroRepository,
            ResultadoJpaRepository resultadoRepository
    ) {
        this.conciliacionRepository = Objects.requireNonNull(
                conciliacionRepository
        );
        this.registroRepository = Objects.requireNonNull(
                registroRepository
        );
        this.resultadoRepository = Objects.requireNonNull(
                resultadoRepository
        );
    }

    public String versionReglas() {
        return MapeadorPersistencia.versionReglas();
    }

    @Transactional(rollbackFor = Exception.class)
    public ResumenConciliacionPersistida ejecutar(
            String nombreA,
            byte[] contenidoA,
            String nombreB,
            byte[] contenidoB
    ) {
        Objects.requireNonNull(contenidoA, "contenidoA");
        Objects.requireNonNull(contenidoB, "contenidoB");

        // 1. Reutilizar las validaciones y reglas cerradas en E05.
        EntradaCsv entradaA = EntradaCsv.preparar(
                Fuente.A, nombreA, contenidoA
        );

        EntradaCsv entradaB = EntradaCsv.preparar(
                Fuente.B, nombreB, contenidoB
        );

        List<RegistroOperativo> registrosA =
                ValidadorFilaCsv.validarEntrada(entradaA);

        List<RegistroOperativo> registrosB =
                ValidadorFilaCsv.validarEntrada(entradaB);

        List<ResultadoConciliacion> resultados =
                MotorConciliacion.conciliar(registrosA, registrosB);

        // 2. Preparar las entidades y su identidad individual.
        ConciliacionEntity conciliacion =
                MapeadorPersistencia.conciliacion(
                        entradaA,
                        entradaB,
                        contenidoA,
                        contenidoB,
                        registrosA.size(),
                        registrosB.size(),
                        LocalDateTime.now(ZoneOffset.UTC)
                );

        IdentityHashMap<RegistroOperativo, RegistroEntity> porIdentidad =
                new IdentityHashMap<>();

        List<RegistroEntity> entidadesRegistro =
                new ArrayList<>(registrosA.size() + registrosB.size());

        Set<ClaveRegistro> claves = new HashSet<>();

        registrarEntradas(
                registrosA,
                Fuente.A,
                conciliacion,
                porIdentidad,
                entidadesRegistro,
                claves
        );

        registrarEntradas(
                registrosB,
                Fuente.B,
                conciliacion,
                porIdentidad,
                entidadesRegistro,
                claves
        );

        // 3. Verificar todas las referencias antes de escribir.
        IdentityHashMap<RegistroOperativo, Boolean> utilizados =
                new IdentityHashMap<>();

        EnumMap<TipoResultado, Long> cantidades =
                new EnumMap<>(TipoResultado.class);

        for (TipoResultado tipo : TipoResultado.values()) {
            cantidades.put(tipo, 0L);
        }

        for (ResultadoConciliacion resultado : resultados) {
            verificarReferencia(
                    resultado.registroA(),
                    Fuente.A,
                    conciliacion,
                    porIdentidad,
                    utilizados
            );

            verificarReferencia(
                    resultado.registroB(),
                    Fuente.B,
                    conciliacion,
                    porIdentidad,
                    utilizados
            );

            cantidades.merge(resultado.tipo(), 1L, Long::sum);
        }

        if (utilizados.size() != entidadesRegistro.size()) {
            throw new IllegalStateException(
                    "Existen registros omitidos en los resultados"
            );
        }

        long parejas =
                cantidades.get(TipoResultado.COINCIDENTE)
                        + cantidades.get(TipoResultado.DISCREPANTE);

        if (
                (long) registrosA.size() + registrosB.size()
                        != resultados.size() + parejas
        ) {
            throw new IllegalStateException(
                    "Balance global de conciliacion inconsistente"
            );
        }

        // 4. Guardar CONCILIACION. Oracle genera el ID.
        ConciliacionEntity guardada =
                conciliacionRepository.saveAndFlush(conciliacion);

        if (guardada.getId() == null || guardada.getId() <= 0) {
            throw new IllegalStateException(
                    "Oracle no devolvio el ID de conciliacion"
            );
        }

        // 5. Guardar REGISTRO, con sus FK hacia la conciliacion.
        List<RegistroEntity> registrosGuardados =
                registroRepository.saveAllAndFlush(entidadesRegistro);

        if (registrosGuardados.size() != entidadesRegistro.size()) {
            throw new IllegalStateException(
                    "Cantidad de registros persistidos inconsistente"
            );
        }

        for (int i = 0; i < entidadesRegistro.size(); i++) {
            RegistroEntity entidad = entidadesRegistro.get(i);

            if (
                    registrosGuardados.get(i) != entidad
                    || entidad.getId() == null
                    || entidad.getId() <= 0
            ) {
                throw new IllegalStateException(
                        "Identidad del registro persistido inconsistente"
                );
            }
        }

        // 6. Las entidades de registro ya tienen IDs de Oracle.
        List<ResultadoEntity> entidadesResultado =
                new ArrayList<>(resultados.size());

        for (ResultadoConciliacion resultado : resultados) {

            RegistroEntity registroA = resultado.registroA() == null
                    ? null
                    : porIdentidad.get(resultado.registroA());

            RegistroEntity registroB = resultado.registroB() == null
                    ? null
                    : porIdentidad.get(resultado.registroB());

            entidadesResultado.add(
                    MapeadorPersistencia.resultado(
                            resultado,
                            guardada,
                            registroA,
                            registroB
                    )
            );
        }

        // 7. Guardar RESULTADO y forzar comprobaciones SQL.
        List<ResultadoEntity> resultadosGuardados =
                resultadoRepository.saveAllAndFlush(entidadesResultado);

        if (resultadosGuardados.size() != entidadesResultado.size()) {
            throw new IllegalStateException(
                    "Cantidad de resultados persistidos inconsistente"
            );
        }

        for (ResultadoEntity resultado : resultadosGuardados) {
            if (resultado.getId() == null || resultado.getId() <= 0) {
                throw new IllegalStateException(
                        "Oracle no devolvio un ID de resultado"
                );
            }
        }

        // El commit ocurre al concluir correctamente el proxy
        // transaccional de Spring. No llamar a commit manualmente.
        return new ResumenConciliacionPersistida(
                guardada.getId(),
                registrosA.size(),
                registrosB.size(),
                cantidades
        );
    }

    private static void registrarEntradas(
            List<RegistroOperativo> registros,
            Fuente fuenteEsperada,
            ConciliacionEntity conciliacion,
            IdentityHashMap<RegistroOperativo, RegistroEntity> porIdentidad,
            List<RegistroEntity> entidades,
            Set<ClaveRegistro> claves
    ) {
        for (RegistroOperativo registro : registros) {

            if (registro.fuente() != fuenteEsperada) {
                throw new IllegalStateException(
                        "Fuente de registro incorrecta"
                );
            }

            ClaveRegistro clave = new ClaveRegistro(
                    registro.fuente(),
                    registro.numeroLinea()
            );

            if (!claves.add(clave)) {
                throw new IllegalStateException(
                        "Fuente y numero de linea duplicados"
                );
            }

            RegistroEntity entidad =
                    MapeadorPersistencia.registro(
                            registro, conciliacion
                    );

            if (porIdentidad.put(registro, entidad) != null) {
                throw new IllegalStateException(
                        "Instancia de registro reutilizada"
                );
            }

            entidades.add(entidad);
        }
    }

    private static void verificarReferencia(
            RegistroOperativo registro,
            Fuente fuenteEsperada,
            ConciliacionEntity conciliacion,
            IdentityHashMap<RegistroOperativo, RegistroEntity> porIdentidad,
            IdentityHashMap<RegistroOperativo, Boolean> utilizados
    ) {
        if (registro == null) {
            return;
        }

        RegistroEntity entidad = porIdentidad.get(registro);

        if (
                entidad == null
                || registro.fuente() != fuenteEsperada
                || !entidad.getFuente().equals(fuenteEsperada.name())
                || entidad.getConciliacion() != conciliacion
        ) {
            throw new IllegalStateException(
                    "Resultado referencia un registro incorrecto"
            );
        }

        if (utilizados.put(registro, Boolean.TRUE) != null) {
            throw new IllegalStateException(
                    "Registro reutilizado en varios resultados"
            );
        }
    }

    private record ClaveRegistro(
            Fuente fuente,
            int numeroLinea
    ) {
    }
}
