package com.minimart.catalog.controller;

import com.minimart.catalog.model.Product;
import com.minimart.catalog.service.CatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/catalog")
@RequiredArgsConstructor
public class CatalogController {
    private final CatalogService catalogService;

    @GetMapping("/products")
    public ResponseEntity<List<Product>> getAll() {
        return ResponseEntity.ok(catalogService.getAllProducts());
    }

    @GetMapping("/products/{id}")
    public ResponseEntity<Product> getOne(@PathVariable Long id) {
        return ResponseEntity.ok(catalogService.getProduct(id));
    }

    @PostMapping("/products")
    public ResponseEntity<Product> create(@RequestBody Product product) {
        return ResponseEntity.ok(catalogService.createProduct(product));
    }

    @PutMapping("/products/{id}/reserve")
    public ResponseEntity<Map<String, Object>> reserve(
            @PathVariable Long id,
            @RequestParam int quantity,
            @RequestHeader(value = "X-Idempotency-Key", required = false, defaultValue = "") String idempotencyKey,
            @RequestHeader(value = "X-Trace-Id", required = false, defaultValue = "") String traceId) {
        return ResponseEntity.ok(catalogService.reserveStock(id, quantity, idempotencyKey, traceId));
    }

    @PutMapping("/products/{id}/release")
    public ResponseEntity<Map<String, Object>> release(
            @PathVariable Long id,
            @RequestParam int quantity,
            @RequestHeader(value = "X-Idempotency-Key", required = false, defaultValue = "") String idempotencyKey,
            @RequestHeader(value = "X-Trace-Id", required = false, defaultValue = "") String traceId) {
        return ResponseEntity.ok(catalogService.releaseStock(id, quantity, idempotencyKey, traceId));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "catalog-service"));
    }
}
