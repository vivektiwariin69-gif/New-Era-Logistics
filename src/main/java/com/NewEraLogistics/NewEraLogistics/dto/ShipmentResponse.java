package com.NewEraLogistics.NewEraLogistics.dto;

import com.NewEraLogistics.NewEraLogistics.enums.ShipmentStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record ShipmentResponse(
        Long id,
        String trackingId,
        String customerName,
        String phoneNumber,
        String source,
        String destination,
        String material,
        BigDecimal weight,
        String currentLocation,
        ShipmentStatus status,
        String statusDisplayName,
        boolean terminal,
        boolean canCancel,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
