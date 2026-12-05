package com.conciliayc.application;

import com.conciliayc.domain.model.TipoResultado;

import java.time.LocalDate;
import java.util.Objects;

public record ResultadoConciliacionLectura(
        long id,
        TipoResultado tipo,
        String referenciaEnvio,
        Integer filaA,
        Integer filaB,
        String camposDiferentes,
        String motivo,
        RegistroLectura a,
        RegistroLectura b
) {

    public ResultadoConciliacionLectura {
        if (id <= 0) {
            throw new IllegalArgumentException(
                    "El ID de resultado debe ser positivo"
            );
        }

        Objects.requireNonNull(tipo, "tipo");
    }

    public record RegistroLectura(
            long id,
            String fuente,
            int numeroLinea,
            String textoOriginal,
            String referenciaEnvio,
            LocalDate fechaRegistro,
            Integer unidades,
            String estado,
            String valido,
            String codigoError
    ) {

        public RegistroLectura {
            if (id <= 0 || numeroLinea < 2) {
                throw new IllegalArgumentException(
                        "Identidad o linea de registro invalida"
                );
            }

            Objects.requireNonNull(fuente, "fuente");
            Objects.requireNonNull(valido, "valido");
        }
    }
}
