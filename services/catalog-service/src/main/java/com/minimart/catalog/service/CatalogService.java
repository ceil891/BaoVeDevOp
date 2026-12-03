package com.minimart.catalog.service;

import com.minimart.catalog.model.CatalogIdempotentRecord;
import com.minimart.catalog.model.Product;
import com.minimart.catalog.repository.CatalogIdempotentRepository;
import com.minimart.catalog.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CatalogService {
    private static final Logger log = LoggerFactory.getLogger(CatalogService.class);
    private final ProductRepository productRepository;
    private final CatalogIdempotentRepository idempotentRepository;

    @Cacheable(value = "all_products")
    public List<Product> getAllProducts() {
        log.info("Fetching all products from DATABASE (cache miss)...");
        return productRepository.findAll();
    }

    @Cacheable(value = "products", key = "#id")
    public Product getProduct(Long id) {
        log.info("Fetching product {} from DATABASE (cache miss)...", id);
        return productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found: " + id));
    }

    @CacheEvict(value = {"products", "all_products"}, allEntries = true)
    public Product createProduct(Product product) {
        log.info("Creating new product and evicting catalog caches");
        return productRepository.save(product);
    }

    @Transactional
    @CacheEvict(value = {"products", "all_products"}, allEntries = true)
    public Map<String, Object> reserveStock(Long productId, int quantity, String idempotencyKey, String traceId) {
        MDC.put("trace.id", traceId);
        try {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                if (idempotentRepository.existsByIdempotencyKey(idempotencyKey)) {
                    log.info("Idempotent reserve stock request detected for key {}. Returning cached success.", idempotencyKey);
                    return Map.of("success", true, "message", "Stock reserved (idempotent duplicate)");
                }
            }

            int updated = productRepository.reserveStock(productId, quantity);
            if (updated == 0) {
                log.warn("Insufficient stock for product {} qty={}", productId, quantity);
                return Map.of("success", false, "message", "Insufficient stock");
            }

            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotentRepository.save(CatalogIdempotentRecord.builder()
                        .idempotencyKey(idempotencyKey)
                        .productId(productId)
                        .operation("RESERVE")
                        .quantity(quantity)
                        .build());
            }

            log.info("Reserved {} units of product {}", quantity, productId);
            return Map.of("success", true, "message", "Stock reserved");
        } finally {
            MDC.remove("trace.id");
        }
    }

    @Transactional
    @CacheEvict(value = {"products", "all_products"}, allEntries = true)
    public Map<String, Object> releaseStock(Long productId, int quantity, String idempotencyKey, String traceId) {
        MDC.put("trace.id", traceId);
        try {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                if (idempotentRepository.existsByIdempotencyKey(idempotencyKey)) {
                    log.info("Idempotent release stock request detected for key {}. Returning cached success.", idempotencyKey);
                    return Map.of("success", true, "message", "Stock released (idempotent duplicate)");
                }
            }

            productRepository.releaseStock(productId, quantity);

            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotentRepository.save(CatalogIdempotentRecord.builder()
                        .idempotencyKey(idempotencyKey)
                        .productId(productId)
                        .operation("RELEASE")
                        .quantity(quantity)
                        .build());
            }

            log.info("Released {} units of product {}", quantity, productId);
            return Map.of("success", true, "message", "Stock released");
        } finally {
            MDC.remove("trace.id");
        }
    }
}
