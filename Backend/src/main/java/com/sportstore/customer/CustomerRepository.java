package com.sportstore.customer;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    // TODO: Bổ sung truy vấn khách hàng khi cần.
}
