package com.minimart.shipping.controller;

import com.minimart.shipping.service.ShippingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/shipping")
@RequiredArgsConstructor
public class ShippingController {
    private final ShippingService shippingService;

    @PostMapping
    public ResponseEntity<Map<String, Object>> createShipment(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-Trace-Id", required = false, defaultValue = "") String traceId) {
        Long orderId = Long.parseLong(body.get("orderId").toString());
        String address = (String) body.getOrDefault("address", "");
        return ResponseEntity.ok(shippingService.createShipment(orderId, address, traceId));
    }

    @PutMapping("/reject-mode")
    public ResponseEntity<Map<String, Object>> setRejectMode(@RequestParam boolean enabled) {
        shippingService.setRejectMode(enabled);
        return ResponseEntity.ok(Map.of(
                "rejectMode", enabled,
                "message", "Reject mode " + (enabled ? "enabled" : "disabled")
        ));
    }

    @GetMapping("/reject-mode")
    public ResponseEntity<Map<String, Object>> getRejectMode() {
        return ResponseEntity.ok(Map.of("rejectMode", shippingService.isRejectMode()));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "shipping-service"));
    }
}
