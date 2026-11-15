package com.minimart.shipping.service;

import com.minimart.shipping.model.Shipment;
import com.minimart.shipping.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@RequiredArgsConstructor
public class ShippingService {
    private static final Logger log = LoggerFactory.getLogger(ShippingService.class);
    private final ShipmentRepository shipmentRepository;

    // Điều kiện từ chối có kiểm soát — bật/tắt bằng API
    private final AtomicBoolean rejectMode = new AtomicBoolean(false);

    // Vùng được giao
    private static final java.util.Set<String> SUPPORTED_ZONES = java.util.Set.of(
            "hanoi", "hochiminh", "danang", "hue", "cantho"
    );

    public boolean isRejectMode() {
        return rejectMode.get();
    }

    public void setRejectMode(boolean enabled) {
        rejectMode.set(enabled);
        log.info("Shipping reject mode set to: {}", enabled);
    }

    public Map<String, Object> createShipment(Long orderId, String address, String traceId) {
        MDC.put("trace.id", traceId);
        try {
            // Kiểm tra vùng giao
            String normalizedAddress = address == null ? "" : address.toLowerCase();
            boolean outOfZone = SUPPORTED_ZONES.stream().noneMatch(normalizedAddress::contains);

            if (rejectMode.get() || outOfZone) {
                // WARN không kèm ngoại lệ — đây là nguyên nhân gốc
                String reason = rejectMode.get()
                        ? "Reject mode is ON (manual override)"
                        : "Address out of delivery zone: " + address;
                log.warn("Shipment rejected for order {} - {}", orderId, reason);

                Shipment shipment = new Shipment();
                shipment.setOrderId(orderId);
                shipment.setCustomerAddress(address != null ? address : "");
                shipment.setStatus("REJECTED");
                shipment.setRejectReason(reason);
                shipmentRepository.save(shipment);

                return Map.of(
                        "accepted", false,
                        "reason", reason,
                        "shipmentStatus", "REJECTED"
                );
            }

            Shipment shipment = new Shipment();
            shipment.setOrderId(orderId);
            shipment.setCustomerAddress(address);
            shipment.setStatus("CREATED");
            shipmentRepository.save(shipment);

            log.info("Shipment created for order {} to address: {}", orderId, address);
            return Map.of(
                    "accepted", true,
                    "shipmentId", shipment.getId(),
                    "shipmentStatus", "CREATED"
            );
        } finally {
            MDC.remove("trace.id");
        }
    }
}
