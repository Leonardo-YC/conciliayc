package com.conciliayc.domain.model;

import java.util.Objects;
import java.util.Set;

public record ResultadoConciliacion(
        TipoResultado tipo,
        RegistroOperativo registroA,
        RegistroOperativo registroB,
        String camposDiferentes,
        String motivo
) {

    private static final Set<String> CAMPOS_PERMITIDOS = Set.of(
            "fecha_registro",
            "unidades",
            "estado",
            "fecha_registro,unidades",
            "fecha_registro,estado",
            "unidades,estado",
            "fecha_registro,unidades,estado"
    );

    public ResultadoConciliacion {

        Objects.requireNonNull(tipo, "tipo");

        if (registroA != null && registroA.fuente() != Fuente.A) {
            throw new IllegalArgumentException(
                    "registroA debe pertenecer a la fuente A"
            );
        }

        if (registroB != null && registroB.fuente() != Fuente.B) {
            throw new IllegalArgumentException(
                    "registroB debe pertenecer a la fuente B"
            );
        }

        switch (tipo) {
            case COINCIDENTE, DISCREPANTE -> {
                if (registroA == null || registroB == null) {
                    throw new IllegalArgumentException(
                            "El resultado requiere ambos registros"
                    );
                }
            }

            case SOLO_A, AMBIGUA_A, INVALIDO_A -> {
                if (registroA == null || registroB != null) {
                    throw new IllegalArgumentException(
                            "El resultado requiere solo registro A"
                    );
                }
            }

            case SOLO_B, AMBIGUA_B, INVALIDO_B -> {
                if (registroA != null || registroB == null) {
                    throw new IllegalArgumentException(
                            "El resultado requiere solo registro B"
                    );
                }
            }
        }

        // INVALIDO_A/B requiere una fila invalida.
        // Las demas categorias requieren filas validas.
        boolean exigeRegistroValido =
                tipo != TipoResultado.INVALIDO_A
                && tipo != TipoResultado.INVALIDO_B;

        if ((registroA != null
                    && registroA.valido() != exigeRegistroValido)
                || (registroB != null
                    && registroB.valido() != exigeRegistroValido)) {
            throw new IllegalArgumentException(
                    "La validez del registro no corresponde al tipo de resultado"
            );
        }

        if (tipo == TipoResultado.DISCREPANTE) {
            if (camposDiferentes == null
                    || !CAMPOS_PERMITIDOS.contains(camposDiferentes)) {
                throw new IllegalArgumentException(
                        "Campos diferentes invalidos"
                );
            }
        } else if (camposDiferentes != null) {
            throw new IllegalArgumentException(
                    "Solo DISCREPANTE admite campos diferentes"
            );
        }

        if (motivo != null && motivo.isEmpty()) {
            motivo = null;
        }

        if (motivo != null
                && motivo.codePointCount(0, motivo.length()) > 200) {
            throw new IllegalArgumentException(
                    "El motivo supera 200 caracteres"
            );
        }
    }
}
