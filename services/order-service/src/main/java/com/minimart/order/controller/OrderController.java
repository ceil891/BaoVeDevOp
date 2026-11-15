package com.minimart.order.controller;

import com.minimart.order.model.Order;
import com.minimart.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<Order> placeOrder(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString();
        }
        Long customerId = Long.parseLong(body.get("customerId").toString());
        Long productId = Long.parseLong(body.get("productId").toString());
        int quantity = Integer.parseInt(body.get("quantity").toString());
        Order order = orderService.placeOrder(customerId, productId, quantity, traceId);
        return ResponseEntity.ok(order);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Order> getOrder(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrder(id));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "order-service"));
    }
}
