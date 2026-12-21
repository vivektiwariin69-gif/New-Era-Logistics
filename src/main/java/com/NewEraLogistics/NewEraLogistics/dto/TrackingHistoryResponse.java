package com.NewEraLogistics.NewEraLogistics.dto;

import com.NewEraLogistics.NewEraLogistics.enums.ShipmentStatus;

import java.time.OffsetDateTime;

public record TrackingHistoryResponse(
        Long id,
        String location,
        ShipmentStatus status,
        String statusDisplayName,
        String description,
        OffsetDateTime updatedAt
) {
}
