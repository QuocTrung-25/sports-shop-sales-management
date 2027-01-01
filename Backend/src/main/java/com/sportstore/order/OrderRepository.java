package com.sportstore.order;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<StoreOrder, Long> {

    @EntityGraph(attributePaths = "items")
    List<StoreOrder> findByCustomerIdAndChannelOrderByCreatedAtDescIdDesc(Long customerId, OrderChannel channel);

    @EntityGraph(attributePaths = "items")
    Optional<StoreOrder> findByIdAndCustomerIdAndChannel(Long id, Long customerId, OrderChannel channel);

    @EntityGraph(attributePaths = "items")
    Optional<StoreOrder> findByOrderCode(String orderCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from StoreOrder o where o.id = :id")
    Optional<StoreOrder> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = "items")
    @Query("""
            select distinct o from StoreOrder o
            where (:channel is null or o.channel = :channel)
              and (:status is null or o.status = :status)
              and (:customerId is null or o.customerId = :customerId)
              and (:sellerId is null or o.sellerId = :sellerId)
              and (:fromTime is null or o.createdAt >= :fromTime)
              and (:toTime is null or o.createdAt <= :toTime)
              and (:search is null
                   or lower(o.orderCode) like lower(concat('%', :search, '%'))
                   or lower(o.recipientName) like lower(concat('%', :search, '%'))
                   or lower(o.recipientPhone) like lower(concat('%', :search, '%')))
            order by o.createdAt desc
            """)
    List<StoreOrder> search(@Param("channel") OrderChannel channel,
                            @Param("status") OrderStatus status,
                            @Param("customerId") Long customerId,
                            @Param("sellerId") Long sellerId,
                            @Param("fromTime") LocalDateTime fromTime,
                            @Param("toTime") LocalDateTime toTime,
                            @Param("search") String search);

    @EntityGraph(attributePaths = "items")
    @Query("""
            select distinct o from StoreOrder o
            where o.channel = com.sportstore.order.OrderChannel.ONLINE
              and o.sellerId is null
              and exists (select item from StoreOrderItem item where item.order = o)
              and not exists (
                  select item from StoreOrderItem item, ProductVariant variant
                  where item.order = o
                    and variant.id = item.variantId
                    and variant.product.sellerId is not null
              )
              and (:status is null or o.status = :status)
              and (:fromTime is null or o.createdAt >= :fromTime)
              and (:toTime is null or o.createdAt <= :toTime)
              and (:search is null
                   or lower(o.orderCode) like lower(concat('%', :search, '%'))
                   or lower(o.recipientName) like lower(concat('%', :search, '%'))
                   or lower(o.recipientPhone) like lower(concat('%', :search, '%')))
            order by o.createdAt desc
            """)
    List<StoreOrder> searchUnassignedOnlineOrders(@Param("status") OrderStatus status,
                                                   @Param("fromTime") LocalDateTime fromTime,
                                                   @Param("toTime") LocalDateTime toTime,
                                                   @Param("search") String search);

    @Query("""
            select case when count(item) > 0 then true else false end
            from StoreOrderItem item, ProductVariant variant
            where item.order.id = :orderId
              and variant.id = item.variantId
              and variant.product.sellerId is not null
            """)
    boolean hasSellerOwnedProduct(@Param("orderId") Long orderId);

    Optional<StoreOrder> findBySepayInvoice(String sepayInvoice);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from StoreOrder o where o.sepayInvoice = :invoice")
    Optional<StoreOrder> lockBySepayInvoice(@Param("invoice") String invoice);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select o from StoreOrder o
            where o.id = :id and o.customerId = :customerId and o.channel = com.sportstore.order.OrderChannel.ONLINE
            """)
    Optional<StoreOrder> lockOnlineOrder(@Param("id") Long id, @Param("customerId") Long customerId);
}
