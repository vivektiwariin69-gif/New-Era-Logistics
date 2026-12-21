package com.NewEraLogistics.NewEraLogistics.dto;

import com.NewEraLogistics.NewEraLogistics.enums.ShipmentStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record ShipmentDetailResponse(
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
        ShipmentStatus lastNonDelayedStatus,
        List<StatusOptionResponse> allowedNextStatuses,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<TrackingHistoryResponse> history
) {
    public record StatusOptionResponse(
            ShipmentStatus value,
            String displayName
    ) {
    }
}
