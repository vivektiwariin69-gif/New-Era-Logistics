package com.NewEraLogistics.NewEraLogistics.dto;

import java.util.List;

public record DashboardResponse(
        long totalShipments,
        long bookedShipments,
        long pickedUpShipments,
        long inTransitShipments,
        long arrivedAtHubShipments,
        long outForDeliveryShipments,
        long deliveredShipments,
        long delayedShipments,
        long cancelledShipments,
        long failedDeliveryShipments,
        long returnedShipments,
        List<ShipmentResponse> recentShipments
) {
}
