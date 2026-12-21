package com.NewEraLogistics.NewEraLogistics.controller;

import com.NewEraLogistics.NewEraLogistics.dto.CancelShipmentRequest;
import com.NewEraLogistics.NewEraLogistics.dto.CreateShipmentRequest;
import com.NewEraLogistics.NewEraLogistics.dto.PagedResponse;
import com.NewEraLogistics.NewEraLogistics.dto.ShipmentDetailResponse;
import com.NewEraLogistics.NewEraLogistics.dto.ShipmentResponse;
import com.NewEraLogistics.NewEraLogistics.dto.TrackingHistoryResponse;
import com.NewEraLogistics.NewEraLogistics.dto.UpdateShipmentRequest;
import com.NewEraLogistics.NewEraLogistics.dto.UpdateTrackingRequest;
import com.NewEraLogistics.NewEraLogistics.enums.ShipmentStatus;
import com.NewEraLogistics.NewEraLogistics.service.ShipmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/shipments")
@RequiredArgsConstructor
@Tag(name = "Admin Shipments", description = "Administrator shipment booking, editing, tracking updates, and cancellation")
@SecurityRequirement(name = "sessionCookie")
public class AdminShipmentController {

    private final ShipmentService shipmentService;

    @PostMapping
    @Operation(summary = "Create a new shipment and generate its unique tracking ID")
    public ResponseEntity<ShipmentResponse> createShipment(@Valid @RequestBody CreateShipmentRequest request) {
        ShipmentResponse created = shipmentService.createShipment(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    @Operation(summary = "List shipments with optional search, status filter, pagination, and sorting")
    public ResponseEntity<PagedResponse<ShipmentResponse>> getShipments(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) ShipmentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir
    ) {
        return ResponseEntity.ok(shipmentService.getShipments(search, status, page, size, sortBy, sortDir));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get full shipment details, allowed next statuses, and tracking history")
    public ResponseEntity<ShipmentDetailResponse> getShipment(@PathVariable Long id) {
        return ResponseEntity.ok(shipmentService.getShipmentById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update editable shipment details without modifying tracking ID or history")
    public ResponseEntity<ShipmentResponse> updateShipment(
            @PathVariable Long id,
            @Valid @RequestBody UpdateShipmentRequest request
    ) {
        return ResponseEntity.ok(shipmentService.updateShipment(id, request));
    }

    @PatchMapping("/{id}/tracking")
    @Operation(summary = "Update shipment location and status with validation and history logging")
    public ResponseEntity<ShipmentDetailResponse> updateTracking(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTrackingRequest request
    ) {
        return ResponseEntity.ok(shipmentService.updateTracking(id, request));
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "Get chronological tracking history for a shipment")
    public ResponseEntity<List<TrackingHistoryResponse>> getTrackingHistory(@PathVariable Long id) {
        return ResponseEntity.ok(shipmentService.getTrackingHistory(id));
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Cancel a shipment and record cancellation in tracking history")
    public ResponseEntity<ShipmentDetailResponse> cancelShipment(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CancelShipmentRequest request
    ) {
        return ResponseEntity.ok(shipmentService.cancelShipment(id, request));
    }
}
