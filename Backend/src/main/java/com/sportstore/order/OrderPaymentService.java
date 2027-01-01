package com.sportstore.order;

import java.util.Set;

import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderPaymentService {
    private static final Set<String> STAFF_ROLES = Set.of("ROLE_SELLER", "ROLE_ADMIN");

    private final OrderRepository orders;
    private final UserAccountRepository accounts;

    public OrderPaymentService(OrderRepository orders, UserAccountRepository accounts) {
        this.orders = orders;
        this.accounts = accounts;
    }

    @Transactional
    public Payment collectCod(Long accountId, Long id) {
        UserAccount staff = accounts.findById(accountId).filter(UserAccount::isEnabled)
                .filter(account -> STAFF_ROLES.contains(account.getRole()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        StoreOrder order = orders.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng."));
        if (!(order.getChannel() == OrderChannel.ONLINE && order.getStatus() == OrderStatus.CONFIRMED
                && order.getPaymentMethod() == PaymentMethod.COD)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Chỉ xác nhận thu tiền cho đơn COD đã được xác nhận.");
        }
        if ("ROLE_SELLER".equals(staff.getRole()) && !staff.getId().equals(order.getSellerId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng của gian hàng.");
        }
        if (!order.paid()) order.markPaid();
        return new Payment(order.paymentStatus());
    }

    @Transactional
    public Payment collectUnassignedCod(Long id, String username) {
        accounts.findByUsername(username)
                .filter(UserAccount::isEnabled)
                .filter(account -> "ROLE_ADMIN".equals(account.getRole()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        StoreOrder order = orders.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng."));
        if (order.getSellerId() != null || order.getChannel() != OrderChannel.ONLINE
                || orders.hasSellerOwnedProduct(order.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng chưa có gian hàng.");
        }
        if (!(order.getStatus() == OrderStatus.CONFIRMED && order.getPaymentMethod() == PaymentMethod.COD)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Chỉ xác nhận thu tiền cho đơn COD đã được xác nhận.");
        }
        if (!order.paid()) order.markPaid();
        return new Payment(order.paymentStatus());
    }

    public record Payment(String paymentStatus) {}
}
