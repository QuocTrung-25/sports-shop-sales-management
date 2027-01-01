package com.sportstore.customer;

import java.util.List;

import com.sportstore.order.OrderResponse;
import com.sportstore.order.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.Authentication;

@RestController
@RequestMapping("/api/customers")
public class CustomerRestController {

    private final CustomerService customerService;
    private final OrderService orderService;

    public CustomerRestController(CustomerService customerService, OrderService orderService) {
        this.customerService = customerService;
        this.orderService = orderService;
    }

    @GetMapping
    public List<CustomerSummary> search(@RequestParam(required = false, defaultValue = "") String q,
                                        Authentication authentication) {
        if (authentication.getAuthorities().stream().anyMatch(a -> "ROLE_SELLER".equals(a.getAuthority()))) {
            return customerService.searchForSeller(q, authentication.getName());
        }
        return customerService.search(q);
    }

    @PostMapping
    public ResponseEntity<Customer> create(@RequestBody CustomerService.CreateCustomerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerService.createAtCounter(request));
    }

    @GetMapping("/{customerId}/orders")
    public List<OrderResponse> customerOrders(@PathVariable Long customerId, Authentication authentication) {
        if (authentication.getAuthorities().stream().anyMatch(a -> "ROLE_SELLER".equals(a.getAuthority()))) {
            return orderService.searchSellerCustomerOrders(customerId, authentication.getName());
        }
        return orderService.searchOrders(null, null, customerId, null, null, null);
    }
}
