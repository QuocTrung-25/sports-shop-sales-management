package com.sportstore.support;

import java.time.Instant;

import com.sportstore.order.OrderChannel;
import com.sportstore.order.OrderStatus;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderSupportRepository extends JpaRepository<OrderSupportMessage, Long> {
    List<OrderSupportMessage> findByOrderIdOrderByIdAsc(Long orderId);

    boolean existsByOrderId(Long orderId);

    @Query("""
            select o.id as orderId, o.orderCode as orderCode, max(m.createdAt) as lastMessageAt
            from StoreOrder o, OrderSupportMessage m
            where o.id = m.orderId and o.channel = :channel
            group by o.id, o.orderCode
            order by max(m.createdAt) desc, o.id desc
            """)
    List<ConversationSummary> findConversations(@Param("channel") OrderChannel channel);

    @Query("""
            select o.id as orderId, o.orderCode as orderCode, max(m.createdAt) as lastMessageAt
            from StoreOrder o, OrderSupportMessage m
            where o.id = m.orderId and o.channel = :channel
              and (o.sellerId = :sellerId or (o.sellerId is null and o.status = :pending))
            group by o.id, o.orderCode
            order by max(m.createdAt) desc, o.id desc
            """)
    List<ConversationSummary> findConversationsForSeller(@Param("channel") OrderChannel channel,
                                                        @Param("sellerId") Long sellerId,
                                                        @Param("pending") OrderStatus pending);

    interface ConversationSummary {
        Long getOrderId();
        String getOrderCode();
        Instant getLastMessageAt();
    }
}
