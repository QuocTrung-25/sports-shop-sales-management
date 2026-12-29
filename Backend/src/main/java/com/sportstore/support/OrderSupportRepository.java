package com.sportstore.support;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderSupportRepository extends JpaRepository<OrderSupportMessage, Long> {
    List<OrderSupportMessage> findByOrderIdOrderByIdAsc(String orderId);

    boolean existsByOrderId(String orderId);

    @Query("""
            select o.id as orderId, o.orderCode as orderCode, max(m.createdAt) as lastMessageAt
            from PurchaseOrder o, OrderSupportMessage m
            where o.id = m.orderId and o.channel = :channel
            group by o.id, o.orderCode
            order by max(m.createdAt) desc, o.id desc
            """)
    List<ConversationSummary> findConversations(@Param("channel") String channel);

    interface ConversationSummary {
        String getOrderId();
        String getOrderCode();
        Instant getLastMessageAt();
    }
}
