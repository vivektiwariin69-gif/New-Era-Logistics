package com.NewEraLogistics.NewEraLogistics.repository;

import com.NewEraLogistics.NewEraLogistics.entity.Shipment;
import com.NewEraLogistics.NewEraLogistics.enums.ShipmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ShipmentRepository extends JpaRepository<Shipment, Long>, JpaSpecificationExecutor<Shipment> {

    Optional<Shipment> findByTrackingIdIgnoreCase(String trackingId);

    boolean existsByTrackingId(String trackingId);

    long countByStatus(ShipmentStatus status);

    @Query("""
            SELECT s.status AS status, COUNT(s) AS total
            FROM Shipment s
            GROUP BY s.status
            """)
    List<StatusCountProjection> countGroupedByStatus();

    interface StatusCountProjection {
        ShipmentStatus getStatus();
        long getTotal();
    }
}
