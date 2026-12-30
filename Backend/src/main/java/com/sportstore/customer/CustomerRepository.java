package com.sportstore.customer;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    List<Customer> findByFullNameContainingIgnoreCaseOrPhoneContaining(String name, String phone);
    boolean existsByPhone(String phone);
    Optional<Customer> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Customer c WHERE c.id = :id")
    Optional<Customer> findByIdForUpdate(@Param("id") Long id);
    Optional<Customer> findByPhone(String phone);

    @Query(value = """
            SELECT DISTINCT c.*
            FROM customers c
            JOIN orders o ON o.customer_id = c.id
            WHERE o.seller_id = :sellerId
              AND o.status = 'COMPLETED'
              AND o.payment_status = 'PAID'
              AND (:query = '' OR LOWER(c.full_name) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR c.phone LIKE CONCAT('%', :query, '%'))
            ORDER BY c.full_name
            """, nativeQuery = true)
    List<Customer> findCustomersForSeller(@Param("sellerId") Long sellerId, @Param("query") String query);

    @Query(value = """
            SELECT o.customer_id AS customerId, SUM(o.total_amount) AS totalSpent
            FROM orders o
            WHERE o.seller_id = :sellerId
              AND o.status = 'COMPLETED'
              AND o.payment_status = 'PAID'
              AND o.customer_id IS NOT NULL
            GROUP BY o.customer_id
            """, nativeQuery = true)
    List<SellerCustomerSpend> sumCompletedPaidSpendBySeller(@Param("sellerId") Long sellerId);

    interface SellerCustomerSpend {
        Long getCustomerId();
        BigDecimal getTotalSpent();
    }
}
