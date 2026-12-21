package com.NewEraLogistics.NewEraLogistics.dto;

import jakarta.validation.constraints.Size;

public record CancelShipmentRequest(
        @Size(max = 200, message = "Location must not exceed 200 characters")
        String location,

        @Size(max = 500, message = "Reason must not exceed 500 characters")
        String reason
) {
}
