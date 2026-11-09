package com.conciliayc.persistence.repository;

import com.conciliayc.persistence.entity.ResultadoEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResultadoJpaRepository
        extends JpaRepository<ResultadoEntity, Long> {
}
