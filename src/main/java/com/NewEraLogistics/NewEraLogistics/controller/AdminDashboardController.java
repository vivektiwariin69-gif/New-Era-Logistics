package com.NewEraLogistics.NewEraLogistics.controller;

import com.NewEraLogistics.NewEraLogistics.dto.DashboardResponse;
import com.NewEraLogistics.NewEraLogistics.service.ShipmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
@Tag(name = "Admin Dashboard", description = "Live shipment statistics and recent bookings")
@SecurityRequirement(name = "sessionCookie")
public class AdminDashboardController {

    private final ShipmentService shipmentService;

    @GetMapping
    @Operation(summary = "Get aggregated shipment dashboard statistics")
    public ResponseEntity<DashboardResponse> getDashboard() {
        return ResponseEntity.ok(shipmentService.getDashboardStats());
    }
}
