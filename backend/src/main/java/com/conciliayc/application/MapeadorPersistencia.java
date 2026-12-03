package com.conciliayc.application;

import com.conciliayc.domain.csv.EntradaCsv;
import com.conciliayc.domain.model.RegistroOperativo;
import com.conciliayc.domain.model.ResultadoConciliacion;
import com.conciliayc.persistence.entity.ConciliacionEntity;
import com.conciliayc.persistence.entity.RegistroEntity;
import com.conciliayc.persistence.entity.ResultadoEntity;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Objects;

final class MapeadorPersistencia {

    private static final String VERSION_REGLAS = "C01-RN-1.0";

    private MapeadorPersistencia() {
        // Clase utilitaria sin estado.
    }

    static String versionReglas() {
        return VERSION_REGLAS;
    }

    static ConciliacionEntity conciliacion(
            EntradaCsv entradaA,
            EntradaCsv entradaB,
            byte[] contenidoA,
            byte[] contenidoB,
            int filasA,
            int filasB,
            LocalDateTime creadaEn
    ) {
        Objects.requireNonNull(entradaA, "entradaA");
        Objects.requireNonNull(entradaB, "entradaB");
        Objects.requireNonNull(contenidoA, "contenidoA");
        Objects.requireNonNull(contenidoB, "contenidoB");
        Objects.requireNonNull(creadaEn, "creadaEn");

        ConciliacionEntity entidad = new ConciliacionEntity();

        entidad.setCreadaEn(creadaEn);
        entidad.setNombreA(entradaA.nombreArchivo());
        entidad.setNombreB(entradaB.nombreArchivo());
        entidad.setHashA(sha256(contenidoA));
        entidad.setHashB(sha256(contenidoB));
        entidad.setFilasA(filasA);
        entidad.setFilasB(filasB);
        entidad.setVersionReglas(VERSION_REGLAS);

        return entidad;
    }

    static RegistroEntity registro(
            RegistroOperativo registro,
            ConciliacionEntity conciliacion
    ) {
        Objects.requireNonNull(registro, "registro");
        Objects.requireNonNull(conciliacion, "conciliacion");

        RegistroEntity entidad = new RegistroEntity();

        entidad.setConciliacion(conciliacion);
        entidad.setFuente(registro.fuente().name());
        entidad.setNumeroLinea(registro.numeroLinea());
        entidad.setTextoOriginal(registro.textoOriginal());
        entidad.setReferenciaEnvio(registro.referenciaEnvio());
        entidad.setFechaRegistro(registro.fechaRegistro());
        entidad.setUnidades(registro.unidades());

        entidad.setEstado(
                registro.estado() == null
                        ? null
                        : registro.estado().name()
        );

        entidad.setValido(registro.valido() ? "S" : "N");

        entidad.setErrorCodigo(
                registro.codigoError() == null
                        ? null
                        : registro.codigoError().name()
        );

        return entidad;
    }

    static ResultadoEntity resultado(
            ResultadoConciliacion resultado,
            ConciliacionEntity conciliacion,
            RegistroEntity registroA,
            RegistroEntity registroB
    ) {
        Objects.requireNonNull(resultado, "resultado");
        Objects.requireNonNull(conciliacion, "conciliacion");

        ResultadoEntity entidad = new ResultadoEntity();

        entidad.setConciliacion(conciliacion);
        entidad.setRegistroA(registroA);
        entidad.setRegistroB(registroB);
        entidad.setTipo(resultado.tipo().name());
        entidad.setCamposDiferentes(resultado.camposDiferentes());
        entidad.setMotivo(resultado.motivo());

        return entidad;
    }

    static String sha256(byte[] contenido) {
        Objects.requireNonNull(contenido, "contenido");

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(contenido));
        }
        catch (NoSuchAlgorithmException excepcion) {
            throw new IllegalStateException(
                    "SHA-256 no disponible", excepcion
            );
        }
    }
}
