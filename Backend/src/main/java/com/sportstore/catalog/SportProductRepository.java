package com.sportstore.catalog;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SportProductRepository extends JpaRepository<SportProduct, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM SportProduct p WHERE p.id = :id")
    Optional<SportProduct> findByIdForUpdate(@Param("id") Long id);
}
