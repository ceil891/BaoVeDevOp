package com.minimart.customer.controller;

import com.minimart.customer.model.Customer;
import com.minimart.customer.service.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/customers")
@RequiredArgsConstructor
public class CustomerController {
    private final CustomerService customerService;

    @GetMapping
    public ResponseEntity<List<Customer>> getAll() {
        return ResponseEntity.ok(customerService.getAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Customer> getOne(@PathVariable Long id) {
        return ResponseEntity.ok(customerService.getCustomer(id));
    }

    @PostMapping
    public ResponseEntity<Customer> create(@RequestBody Customer customer) {
        return ResponseEntity.ok(customerService.createCustomer(customer));
    }

    @PutMapping("/{id}/deduct")
    public ResponseEntity<Map<String, Object>> deduct(
            @PathVariable Long id,
            @RequestParam BigDecimal amount,
            @RequestHeader(value = "X-Trace-Id", required = false, defaultValue = "") String traceId) {
        return ResponseEntity.ok(customerService.deductBalance(id, amount, traceId));
    }

    @PutMapping("/{id}/refund")
    public ResponseEntity<Map<String, Object>> refund(
            @PathVariable Long id,
            @RequestParam BigDecimal amount,
            @RequestHeader(value = "X-Trace-Id", required = false, defaultValue = "") String traceId) {
        return ResponseEntity.ok(customerService.refundBalance(id, amount, traceId));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "customer-service"));
    }
}
