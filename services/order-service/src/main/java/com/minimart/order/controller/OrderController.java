package com.minimart.order.controller;

import com.minimart.order.dto.CartResponse;
import com.minimart.order.dto.OrderItemRequest;
import com.minimart.order.model.Order;
import com.minimart.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orderService;

    private Long resolveCustomerId(String userIdHeader, Map<String, Object> body) {
        if (userIdHeader != null && !userIdHeader.isBlank()) {
            return Long.parseLong(userIdHeader);
        } else if (body != null && body.containsKey("customerId") && body.get("customerId") != null) {
            return Long.parseLong(body.get("customerId").toString());
        } else {
            throw new IllegalArgumentException("User identity missing. Please login or pass customerId.");
        }
    }

    @PostMapping
    public ResponseEntity<Order> placeOrder(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString();
        }
        Long customerId = resolveCustomerId(userIdHeader, body);

        // Hỗ trợ cả 2 dạng: Multi-item hoặc Single-item
        List<OrderItemRequest> itemRequests = new ArrayList<>();
        if (body.containsKey("items") && body.get("items") instanceof List<?> list) {
            for (Object obj : list) {
                if (obj instanceof Map<?, ?> itemMap) {
                    Long pid = Long.parseLong(itemMap.get("productId").toString());
                    int qty = Integer.parseInt(itemMap.get("quantity").toString());
                    itemRequests.add(new OrderItemRequest(pid, qty));
                }
            }
        } else if (body.containsKey("productId") && body.containsKey("quantity")) {
            Long productId = Long.parseLong(body.get("productId").toString());
            int quantity = Integer.parseInt(body.get("quantity").toString());
            itemRequests.add(new OrderItemRequest(productId, quantity));
        } else {
            throw new IllegalArgumentException("Invalid order payload. Provide 'items' array or 'productId' and 'quantity'.");
        }

        Order order = orderService.placeOrder(customerId, itemRequests, traceId);
        return ResponseEntity.ok(order);
    }

    @GetMapping("/my")
    public ResponseEntity<List<Order>> getMyOrders(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestParam(value = "customerId", required = false) Long customerIdParam) {
        Long customerId = userIdHeader != null && !userIdHeader.isBlank()
                ? Long.parseLong(userIdHeader)
                : customerIdParam;
        if (customerId == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(orderService.getOrdersByCustomer(customerId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Order> getOrder(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrder(id));
    }

    // ── GIỎ HÀNG (CART ENDPOINTS) ─────────────────────────────────────────────

    @GetMapping("/cart")
    public ResponseEntity<CartResponse> getCart(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestParam(value = "customerId", required = false) Long customerIdParam) {
        Long customerId = userIdHeader != null && !userIdHeader.isBlank() ? Long.parseLong(userIdHeader) : customerIdParam;
        if (customerId == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(orderService.getCart(customerId));
    }

    @PostMapping("/cart")
    public ResponseEntity<CartResponse> addToCart(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader) {
        Long customerId = resolveCustomerId(userIdHeader, body);
        Long productId = Long.parseLong(body.get("productId").toString());
        int quantity = Integer.parseInt(body.getOrDefault("quantity", 1).toString());
        return ResponseEntity.ok(orderService.addToCart(customerId, productId, quantity));
    }

    @DeleteMapping("/cart/{productId}")
    public ResponseEntity<CartResponse> removeFromCart(
            @PathVariable Long productId,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestParam(value = "customerId", required = false) Long customerIdParam) {
        Long customerId = userIdHeader != null && !userIdHeader.isBlank() ? Long.parseLong(userIdHeader) : customerIdParam;
        if (customerId == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(orderService.removeFromCart(customerId, productId));
    }

    @DeleteMapping("/cart")
    public ResponseEntity<Map<String, String>> clearCart(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestParam(value = "customerId", required = false) Long customerIdParam) {
        Long customerId = userIdHeader != null && !userIdHeader.isBlank() ? Long.parseLong(userIdHeader) : customerIdParam;
        if (customerId == null) {
            return ResponseEntity.badRequest().build();
        }
        orderService.clearCart(customerId);
        return ResponseEntity.ok(Map.of("message", "Cart cleared"));
    }

    @PostMapping("/checkout")
    public ResponseEntity<Order> checkout(
            @RequestBody(required = false) Map<String, Object> body,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString();
        }
        Long customerId = resolveCustomerId(userIdHeader, body != null ? body : Map.of());
        Order order = orderService.checkoutCart(customerId, traceId);
        return ResponseEntity.ok(order);
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "order-service"));
    }
}
