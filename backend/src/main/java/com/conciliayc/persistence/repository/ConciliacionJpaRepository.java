package com.conciliayc.persistence.repository;

import com.conciliayc.persistence.entity.ConciliacionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConciliacionJpaRepository
        extends JpaRepository<ConciliacionEntity, Long> {
}
