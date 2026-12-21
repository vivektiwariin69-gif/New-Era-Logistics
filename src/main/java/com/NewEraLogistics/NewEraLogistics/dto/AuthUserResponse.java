package com.NewEraLogistics.NewEraLogistics.dto;

public record AuthUserResponse(
        String username,
        String role,
        boolean authenticated
) {
}
