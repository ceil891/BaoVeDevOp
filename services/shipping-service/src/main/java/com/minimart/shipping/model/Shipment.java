package com.minimart.shipping.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "shipments")
@Data
@NoArgsConstructor
public class Shipment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long orderId;

    @Column(nullable = false)
    private String customerAddress;

    @Column(nullable = false)
    private String status; // CREATED, REJECTED

    private String rejectReason;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
