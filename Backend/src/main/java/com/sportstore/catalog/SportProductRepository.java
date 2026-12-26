package com.sportstore.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SportProductRepository extends JpaRepository<SportProduct, String> {
}
