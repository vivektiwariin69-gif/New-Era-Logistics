package com.NewEraLogistics.NewEraLogistics.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateShipmentRequest(
        @NotBlank(message = "Customer name is required")
        @Size(min = 2, max = 150, message = "Customer name must be between 2 and 150 characters")
        String customerName,

        @NotBlank(message = "Phone number is required")
        @Pattern(
                regexp = "^[+]?[0-9\\s\\-()]{7,20}$",
                message = "Enter a valid phone number (7 to 20 digits/symbols)"
        )
        String phoneNumber,

        @NotBlank(message = "Source location is required")
        @Size(min = 2, max = 150, message = "Source must be between 2 and 150 characters")
        String source,

        @NotBlank(message = "Destination location is required")
        @Size(min = 2, max = 150, message = "Destination must be between 2 and 150 characters")
        String destination,

        @NotBlank(message = "Material description is required")
        @Size(min = 2, max = 200, message = "Material must be between 2 and 200 characters")
        String material,

        @NotNull(message = "Weight is required")
        @DecimalMin(value = "0.01", message = "Weight must be greater than 0")
        @DecimalMax(value = "999999.99", message = "Weight exceeds maximum allowed value")
        @Digits(integer = 10, fraction = 2, message = "Weight can have at most 2 decimal places")
        BigDecimal weight,

        @Size(max = 200, message = "Initial location must not exceed 200 characters")
        String initialLocation,

        @Size(max = 500, message = "Booking note must not exceed 500 characters")
        String bookingNote
) {
}
