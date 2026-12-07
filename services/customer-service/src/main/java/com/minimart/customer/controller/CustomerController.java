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

    @GetMapping("/me")
    public ResponseEntity<Customer> getMe(
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        if (userId == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(customerService.getCustomer(userId));
    }

    @PostMapping("/me/topup")
    public ResponseEntity<?> topUpMe(
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @RequestHeader(value = "X-Trace-Id", required = false, defaultValue = "") String traceId,
            @RequestBody Map<String, Object> body) {
        if (userId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "BAD_REQUEST", "message", "User identity missing"));
        }
        try {
            BigDecimal amount = new BigDecimal(body.get("amount").toString());
            return ResponseEntity.ok(customerService.topUpBalance(userId, amount, traceId));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "BAD_REQUEST", "message", e.getMessage()));
        }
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
            @RequestHeader(value = "X-Idempotency-Key", required = false, defaultValue = "") String idempotencyKey,
            @RequestHeader(value = "X-Trace-Id", required = false, defaultValue = "") String traceId) {
        return ResponseEntity.ok(customerService.deductBalance(id, amount, idempotencyKey, traceId));
    }

    @PutMapping("/{id}/refund")
    public ResponseEntity<Map<String, Object>> refund(
            @PathVariable Long id,
            @RequestParam BigDecimal amount,
            @RequestHeader(value = "X-Idempotency-Key", required = false, defaultValue = "") String idempotencyKey,
            @RequestHeader(value = "X-Trace-Id", required = false, defaultValue = "") String traceId) {
        return ResponseEntity.ok(customerService.refundBalance(id, amount, idempotencyKey, traceId));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "customer-service"));
    }
}
