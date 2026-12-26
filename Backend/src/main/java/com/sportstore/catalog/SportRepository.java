package com.sportstore.catalog;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface SportRepository extends JpaRepository<Sport, Long> {
    Optional<Sport> findByNameIgnoreCase(String name);

    @Modifying
    @Transactional
    @Query(value = "INSERT INTO sports (name) VALUES (:name) ON DUPLICATE KEY UPDATE id = id", nativeQuery = true)
    void ensureExists(@Param("name") String name);
}
