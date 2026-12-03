package com.minimart.catalog.repository;

import com.minimart.catalog.model.CatalogIdempotentRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CatalogIdempotentRepository extends JpaRepository<CatalogIdempotentRecord, Long> {
    Optional<CatalogIdempotentRecord> findByIdempotencyKey(String idempotencyKey);
    boolean existsByIdempotencyKey(String idempotencyKey);
}
