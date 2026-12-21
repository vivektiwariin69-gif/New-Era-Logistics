package com.NewEraLogistics.NewEraLogistics.dto;

public record CsrfTokenResponse(
        String headerName,
        String parameterName,
        String token
) {
}
