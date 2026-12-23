package com.sportstore.customer;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
public class CustomerRestController {

    private final CustomerRepository customers;

    public CustomerRestController(CustomerRepository customers) {
        this.customers = customers;
    }

    @GetMapping
    public List<Customer> search(@RequestParam(required = false, defaultValue = "") String q) {
        if (q.isBlank()) return customers.findAll();
        return customers.findByFullNameContainingIgnoreCaseOrPhoneContaining(q, q);
    }

    @PostMapping
    public ResponseEntity<Customer> create(@RequestBody Customer request) {
        request.setId(null);
        request.setUserId(null);
        if (request.getTier() == null || request.getTier().isBlank()) request.setTier("STANDARD");
        return ResponseEntity.status(HttpStatus.CREATED).body(customers.save(request));
    }
}
