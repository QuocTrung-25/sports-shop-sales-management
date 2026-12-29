package com.sportstore.customer;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, String> {
    List<Customer> findByNameContainingIgnoreCaseOrPhoneContaining(String name, String phone);
    Optional<Customer> findByUserId(String userId);
    Optional<Customer> findByPhone(String phone);
    boolean existsByPhone(String phone);
}
