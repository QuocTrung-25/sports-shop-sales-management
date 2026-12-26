package com.sportstore.order;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<PurchaseOrder, String> {
    List<PurchaseOrder> findByCustomerIdAndChannelOrderByCreatedAtDescIdDesc(String customerId, String channel);
    Optional<PurchaseOrder> findByIdAndCustomerIdAndChannel(String id, String customerId, String channel);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select purchase from PurchaseOrder purchase
            where purchase.id = :id and purchase.customerId = :customerId and purchase.channel = 'ONLINE'
            """)
    Optional<PurchaseOrder> lockOnlineOrder(@Param("id") String id, @Param("customerId") String customerId);
}
