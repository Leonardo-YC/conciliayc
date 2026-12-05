package com.conciliayc.persistence.repository;

import com.conciliayc.persistence.entity.ResultadoEntity;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ResultadoJpaRepository
        extends JpaRepository<ResultadoEntity, Long> {

    @Query("""
            SELECT r.tipo, COUNT(r)
            FROM ResultadoEntity r
            WHERE r.conciliacion.id = :conciliacionId
            GROUP BY r.tipo
            """)
    List<Object[]> contarPorTipo(
            @Param("conciliacionId") long conciliacionId
    );

    @Query(
            value = """
                    SELECT r, a, b
                    FROM ResultadoEntity r
                    LEFT JOIN r.registroA a
                    LEFT JOIN r.registroB b
                    WHERE r.conciliacion.id = :conciliacionId
                      AND (:tipo IS NULL OR r.tipo = :tipo)
                    ORDER BY
                        CASE
                            WHEN COALESCE(
                                a.referenciaEnvio,
                                b.referenciaEnvio
                            ) IS NULL
                            THEN 1
                            ELSE 0
                        END ASC,
                        COALESCE(
                            a.referenciaEnvio,
                            b.referenciaEnvio
                        ) ASC,
                        COALESCE(a.fuente, b.fuente) ASC,
                        COALESCE(
                            a.numeroLinea,
                            b.numeroLinea
                        ) ASC
                    """,
            countQuery = """
                    SELECT COUNT(r)
                    FROM ResultadoEntity r
                    WHERE r.conciliacion.id = :conciliacionId
                      AND (:tipo IS NULL OR r.tipo = :tipo)
                    """
    )
    Page<Object[]> consultarPagina(
            @Param("conciliacionId") long conciliacionId,
            @Param("tipo") String tipo,
            Pageable pageable
    );
}
