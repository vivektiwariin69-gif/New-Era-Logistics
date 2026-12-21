package com.NewEraLogistics.NewEraLogistics.dto;

import com.NewEraLogistics.NewEraLogistics.enums.ShipmentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateTrackingRequest(
        @NotBlank(message = "Location is required")
        @Size(min = 2, max = 200, message = "Location must be between 2 and 200 characters")
        String location,

        @NotNull(message = "Status is required")
        ShipmentStatus status,

        @NotBlank(message = "Tracking update description is required")
        @Size(min = 3, max = 500, message = "Description must be between 3 and 500 characters")
        String description
) {
}
