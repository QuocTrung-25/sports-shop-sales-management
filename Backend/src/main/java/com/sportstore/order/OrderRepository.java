package com.sportstore.order;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.math.BigDecimal;
import java.util.Collection;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
                            @Param("fromTime") LocalDateTime fromTime,
                            @Param("toTime") LocalDateTime toTime,
                            @Param("search") String search);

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

    @EntityGraph(attributePaths = "items")
    List<StoreOrder> findAllByIdIn(Collection<Long> ids);

    @Query(value = """
            select o.id from StoreOrder o
            where (o.sellerId = :sellerId
                   or (o.sellerId is null
                       and o.channel = com.sportstore.order.OrderChannel.ONLINE
                       and o.status = com.sportstore.order.OrderStatus.PENDING))
              and (:channel is null or o.channel = :channel)
              and (:status is null or o.status = :status)
              and (:customerId is null or o.customerId = :customerId)
              and (:fromTime is null or o.createdAt >= :fromTime)
              and (:toTime is null or o.createdAt <= :toTime)
              and (:search is null
                   or lower(o.orderCode) like lower(concat('%', :search, '%'))
                   or lower(o.recipientName) like lower(concat('%', :search, '%'))
                   or lower(o.recipientPhone) like lower(concat('%', :search, '%')))
            """,
            countQuery = """
                    select count(o.id) from StoreOrder o
                    where (o.sellerId = :sellerId
                           or (o.sellerId is null
                               and o.channel = com.sportstore.order.OrderChannel.ONLINE
                               and o.status = com.sportstore.order.OrderStatus.PENDING))
                      and (:channel is null or o.channel = :channel)
                      and (:status is null or o.status = :status)
                      and (:customerId is null or o.customerId = :customerId)
                      and (:fromTime is null or o.createdAt >= :fromTime)
                      and (:toTime is null or o.createdAt <= :toTime)
                      and (:search is null
                           or lower(o.orderCode) like lower(concat('%', :search, '%'))
                           or lower(o.recipientName) like lower(concat('%', :search, '%'))
                           or lower(o.recipientPhone) like lower(concat('%', :search, '%')))
                    """)
    Page<Long> searchSellerOrderIds(@Param("sellerId") Long sellerId,
                                    @Param("channel") OrderChannel channel,
                                    @Param("status") OrderStatus status,
                                    @Param("customerId") Long customerId,
                                    @Param("fromTime") LocalDateTime fromTime,
                                    @Param("toTime") LocalDateTime toTime,
                                    @Param("search") String search,
                                    Pageable pageable);

    long countBySellerId(Long sellerId);

    long countBySellerIdAndStatus(Long sellerId, OrderStatus status);

    @Query("select count(o) from StoreOrder o where o.status = :pending and "
            + "(o.sellerId = :sellerId or (o.sellerId is null and o.channel = :online))")
    long countPendingForSeller(@Param("sellerId") Long sellerId,
                               @Param("pending") OrderStatus pending,
                               @Param("online") OrderChannel online);

    @Query("select coalesce(sum(o.totalAmount), 0) from StoreOrder o "
            + "where o.sellerId = :sellerId and o.channel = :channel and o.status = :completed")
    BigDecimal sumCompletedSales(@Param("sellerId") Long sellerId,
                                 @Param("channel") OrderChannel channel,
                                 @Param("completed") OrderStatus completed);

    @Query(value = """
            select cast(created_at as date) as saleDate, channel as channel,
                   count(*) as orderCount, coalesce(sum(total_amount), 0) as revenue
            from orders
            where seller_id = :sellerId and status = 'COMPLETED' and created_at >= :fromTime
            group by cast(created_at as date), channel
            order by cast(created_at as date), channel
            """, nativeQuery = true)
    List<DailySellerSales> findDailySellerSales(@Param("sellerId") Long sellerId,
                                                @Param("fromTime") LocalDateTime fromTime);

    interface DailySellerSales {
        java.time.LocalDate getSaleDate();
        String getChannel();
        long getOrderCount();
        BigDecimal getRevenue();
    }
}
