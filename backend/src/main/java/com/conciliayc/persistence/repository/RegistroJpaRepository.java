package com.conciliayc.persistence.repository;

import com.conciliayc.persistence.entity.RegistroEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegistroJpaRepository
        extends JpaRepository<RegistroEntity, Long> {
}
