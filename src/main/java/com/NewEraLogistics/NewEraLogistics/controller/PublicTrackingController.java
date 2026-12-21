package com.NewEraLogistics.NewEraLogistics.controller;

import com.NewEraLogistics.NewEraLogistics.dto.PublicShipmentTrackingResponse;
import com.NewEraLogistics.NewEraLogistics.service.ShipmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/shipments")
@RequiredArgsConstructor
@Tag(name = "Public Tracking", description = "Customer-facing public shipment tracking endpoint")
public class PublicTrackingController {

    private final ShipmentService shipmentService;

    @GetMapping("/track/{trackingId}")
    @Operation(summary = "Track a shipment by its unique tracking ID")
    public ResponseEntity<PublicShipmentTrackingResponse> trackShipment(@PathVariable String trackingId) {
        return ResponseEntity.ok(shipmentService.getPublicTracking(trackingId));
    }
}
