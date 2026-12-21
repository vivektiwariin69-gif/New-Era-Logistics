package com.NewEraLogistics.NewEraLogistics.dto;

import com.NewEraLogistics.NewEraLogistics.enums.ShipmentStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Customer-facing tracking response. Deliberately excludes internal database IDs
 * and sensitive contact details such as phone numbers.
 */
public record PublicShipmentTrackingResponse(
        String trackingId,
        String customerName,
        String source,
        String destination,
        String material,
        BigDecimal weight,
        String currentLocation,
        ShipmentStatus status,
        String statusDisplayName,
        OffsetDateTime bookingDate,
        OffsetDateTime lastUpdated,
        List<PublicTrackingEventResponse> trackingHistory
) {
    public record PublicTrackingEventResponse(
            String location,
            ShipmentStatus status,
            String statusDisplayName,
            String description,
            OffsetDateTime updatedAt
    ) {
    }
}
