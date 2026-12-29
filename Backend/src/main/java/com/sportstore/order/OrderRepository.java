package com.sportstore.order;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<PurchaseOrder, String> {
    Optional<PurchaseOrder> findBySepayInvoice(String invoice);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from PurchaseOrder o where o.sepayInvoice = :invoice")
    Optional<PurchaseOrder> lockBySepayInvoice(@Param("invoice") String invoice);

    List<PurchaseOrder> findByChannelOrderByCreatedAtDescIdDesc(String channel);

    @EntityGraph(attributePaths = "items")
    List<PurchaseOrder> findByCustomerIdAndChannelOrderByCreatedAtDescIdDesc(String customerId, String channel);
    Optional<PurchaseOrder> findByIdAndCustomerIdAndChannel(String id, String customerId, String channel);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from PurchaseOrder o where o.id = :id")
    Optional<PurchaseOrder> findByIdForUpdate(@Param("id") String id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select purchase from PurchaseOrder purchase
            where purchase.id = :id and purchase.customerId = :customerId and purchase.channel = 'ONLINE'
            """)
    Optional<PurchaseOrder> lockOnlineOrder(@Param("id") String id, @Param("customerId") String customerId);
}
