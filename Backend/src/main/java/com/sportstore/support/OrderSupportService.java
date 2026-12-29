package com.sportstore.support;

import java.time.Instant;

import com.sportstore.order.OrderStatus;
import com.sportstore.order.OrderChannel;
import java.util.List;

import com.sportstore.customer.Customer;
import com.sportstore.customer.CustomerRepository;
import com.sportstore.order.OrderRepository;
import com.sportstore.order.StoreOrder;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderSupportService {
    private final OrderSupportRepository messages;
    private final OrderRepository orders;
    private final CustomerRepository customers;
    private final UserAccountRepository accounts;

    public OrderSupportService(OrderSupportRepository messages, OrderRepository orders, CustomerRepository customers,
                               UserAccountRepository accounts) {
        this.messages = messages;
        this.orders = orders;
        this.customers = customers;
        this.accounts = accounts;
    }

    @Transactional(readOnly = true)
    public List<Conversation> inbox(Long accountId) {
        UserAccount staff = requireStaff(accountId);
        var conversations = "ROLE_ADMIN".equals(staff.getRole())
                ? messages.findConversations(OrderChannel.ONLINE)
                : messages.findConversationsForSeller(OrderChannel.ONLINE, staff.getId(), OrderStatus.PENDING);
        return conversations.stream()
                .map(row -> new Conversation(row.getOrderId(), row.getOrderCode(), row.getLastMessageAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public History history(Long accountId, Long orderId, boolean staff) {
        UserAccount user = staff ? requireStaff(accountId) : requireBuyer(accountId);
        StoreOrder order = requireOrder(user, orderId, staff, false);
        List<Message> history = messages.findByOrderIdOrderByIdAsc(orderId).stream()
                .map(OrderSupportService::response).toList();
        return new History(history, cancelled(order));
    }

    @Transactional
    public Message send(Long accountId, Long orderId, boolean staff, String content) {
        UserAccount sender = staff ? requireStaff(accountId) : requireBuyer(accountId);
        StoreOrder order = requireOrder(sender, orderId, staff, true);
        if (cancelled(order)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Đơn đã hủy. Bạn chỉ có thể xem lại tin nhắn.");
        }
        String text = content == null ? "" : content.strip();
        if (text.isEmpty() || text.length() > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nhập tin nhắn từ 1 đến 1.000 ký tự.");
        }
        return response(messages.save(new OrderSupportMessage(orderId, sender.getId(), staff, text)));
    }

    private StoreOrder requireOrder(UserAccount user, Long orderId, boolean staff, boolean lock) {
        if (staff) {
            StoreOrder order = (lock ? orders.findByIdForUpdate(orderId) : orders.findById(orderId))
                    .orElseThrow(OrderSupportService::missing);
            if (order.getChannel() != OrderChannel.ONLINE || !messages.existsByOrderId(orderId)) throw missing();
            if ("ROLE_SELLER".equals(user.getRole())
                    && !user.getId().equals(order.getSellerId())
                    && !(order.getSellerId() == null && order.getStatus() == OrderStatus.PENDING)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Đơn hàng nằm ngoài phạm vi xử lý của bạn.");
            }
            return order;
        }

        Long customerId = customers.findByUserId(user.getId()).map(Customer::getId)
                .orElseThrow(OrderSupportService::missing);
        StoreOrder order = (lock ? orders.findByIdForUpdate(orderId) : orders.findById(orderId))
                .orElseThrow(OrderSupportService::missing);
        if (order.getChannel() != OrderChannel.ONLINE || !customerId.equals(order.getCustomerId())) {
            throw missing();
        }
        return order;
    }

    private static boolean cancelled(StoreOrder order) {
        return order.getStatus() == OrderStatus.CANCELLED;
    }

    private UserAccount requireStaff(Long accountId) {
        return accounts.findById(accountId).filter(UserAccount::isEnabled)
                .filter(account -> "ROLE_SELLER".equals(account.getRole())
                        || "ROLE_ADMIN".equals(account.getRole()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    private UserAccount requireBuyer(Long accountId) {
        return accounts.findById(accountId).filter(UserAccount::isEnabled)
                .filter(account -> "ROLE_CUSTOMER".equals(account.getRole()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng hoặc cuộc trò chuyện.");
    }

    private static Message response(OrderSupportMessage message) {
        return new Message(message.getId(), message.isFromStaff(), message.getContent(), message.getCreatedAt());
    }

    public record Conversation(Long orderId, String orderCode, Instant lastMessageAt) {}
    public record History(List<Message> messages, boolean cancelled) {}
    public record Message(Long id, boolean fromStaff, String content, Instant createdAt) {}
}
