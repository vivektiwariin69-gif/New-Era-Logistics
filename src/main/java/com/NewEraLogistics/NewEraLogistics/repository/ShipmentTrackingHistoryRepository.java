package com.NewEraLogistics.NewEraLogistics.repository;

import com.NewEraLogistics.NewEraLogistics.entity.ShipmentTrackingHistory;
import com.NewEraLogistics.NewEraLogistics.enums.ShipmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ShipmentTrackingHistoryRepository extends JpaRepository<ShipmentTrackingHistory, Long> {

    List<ShipmentTrackingHistory> findByShipmentIdOrderByUpdatedAtAscIdAsc(Long shipmentId);

    Optional<ShipmentTrackingHistory> findTopByShipmentIdAndStatusNotOrderByUpdatedAtDescIdDesc(
            Long shipmentId,
            ShipmentStatus excludedStatus
    );
}
