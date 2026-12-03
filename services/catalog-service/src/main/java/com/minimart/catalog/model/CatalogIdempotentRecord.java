package com.minimart.catalog.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "catalog_idempotency_keys")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CatalogIdempotentRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String idempotencyKey;

    @Column(nullable = false)
    private Long productId;

    @Column(nullable = false)
    private String operation;

    @Column(nullable = false)
    private int quantity;

    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
