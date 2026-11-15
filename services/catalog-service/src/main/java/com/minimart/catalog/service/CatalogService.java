package com.minimart.catalog.service;

import com.minimart.catalog.model.Product;
import com.minimart.catalog.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CatalogService {
    private static final Logger log = LoggerFactory.getLogger(CatalogService.class);
    private final ProductRepository productRepository;

    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    public Product getProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found: " + id));
    }

    public Product createProduct(Product product) {
        return productRepository.save(product);
    }

    @Transactional
    public Map<String, Object> reserveStock(Long productId, int quantity, String traceId) {
        MDC.put("trace.id", traceId);
        try {
            int updated = productRepository.reserveStock(productId, quantity);
            if (updated == 0) {
                log.warn("Insufficient stock for product {} qty={}", productId, quantity);
                return Map.of("success", false, "message", "Insufficient stock");
            }
            log.info("Reserved {} units of product {}", quantity, productId);
            return Map.of("success", true, "message", "Stock reserved");
        } finally {
            MDC.remove("trace.id");
        }
    }

    @Transactional
    public Map<String, Object> releaseStock(Long productId, int quantity, String traceId) {
        MDC.put("trace.id", traceId);
        try {
            productRepository.releaseStock(productId, quantity);
            log.info("Released {} units of product {}", quantity, productId);
            return Map.of("success", true, "message", "Stock released");
        } finally {
            MDC.remove("trace.id");
        }
    }
}
