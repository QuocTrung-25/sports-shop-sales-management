package com.sportstore.customer;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import com.sportstore.common.PageRequestFactory;
import com.sportstore.common.PageResponse;
import com.sportstore.order.OrderResponse;
import com.sportstore.order.OrderService;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/seller/customers")
@PreAuthorize("hasAnyRole('SELLER', 'ADMIN')")
public class SellerCustomerRestController {

    private final CustomerService customers;
    private final OrderService orders;
    private final UserAccountRepository accounts;

    public SellerCustomerRestController(CustomerService customers, OrderService orders, UserAccountRepository accounts) {
        this.customers = customers;
        this.orders = orders;
        this.accounts = accounts;
    }

    @GetMapping
    public PageResponse<SellerCustomerResponse> search(java.security.Principal principal,
                                         @RequestParam(required = false) String q,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "10") int size,
                                         @RequestParam(defaultValue = "fullName") String sortBy,
                                         @RequestParam(defaultValue = "asc") String direction) {
        Pageable pageable = PageRequestFactory.create(page, size, sortBy, direction,
                "fullName", Set.of("id", "fullName", "phone", "totalSpent"));
        PageResponse<Customer> result = customers.searchSellerCustomers(
                accountId(principal), q, pageable);
        List<SellerCustomerResponse> content = result.content().stream()
                .map(customer -> new SellerCustomerResponse(customer.getId(), customer.getFullName(), customer.getPhone(),
                        customer.getTier(), customer.getTotalSpent()))
                .toList();
        return new PageResponse<>(content, result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    @GetMapping("/{customerId}/orders")
    public PageResponse<OrderResponse> history(java.security.Principal principal,
                                               @PathVariable Long customerId,
                                               @RequestParam(required = false) String channel,
                                               @RequestParam(required = false) String status,
                                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                               @RequestParam(required = false) String q,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "10") int size,
                                               @RequestParam(defaultValue = "createdAt") String sortBy,
                                               @RequestParam(defaultValue = "desc") String direction) {
        Pageable pageable = PageRequestFactory.create(page, size, sortBy, direction,
                "createdAt", Set.of("id", "createdAt", "orderCode", "totalAmount", "status"));
        return orders.searchSellerOrders(accountId(principal),
                channel, status, customerId, from, to, q, pageable);
    }

    private Long accountId(java.security.Principal principal) {
        return accounts.findByUsername(principal.getName()).filter(UserAccount::isEnabled)
                .map(UserAccount::getId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    public record SellerCustomerResponse(Long id, String name, String phone, String tier, BigDecimal totalSpent) {
    }
}
