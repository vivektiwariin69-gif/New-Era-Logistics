package com.NewEraLogistics.NewEraLogistics.service;

import com.NewEraLogistics.NewEraLogistics.dto.CancelShipmentRequest;
import com.NewEraLogistics.NewEraLogistics.dto.CreateShipmentRequest;
import com.NewEraLogistics.NewEraLogistics.dto.DashboardResponse;
import com.NewEraLogistics.NewEraLogistics.dto.PublicShipmentTrackingResponse;
import com.NewEraLogistics.NewEraLogistics.dto.ShipmentDetailResponse;
import com.NewEraLogistics.NewEraLogistics.dto.ShipmentResponse;
import com.NewEraLogistics.NewEraLogistics.dto.UpdateShipmentRequest;
import com.NewEraLogistics.NewEraLogistics.dto.UpdateTrackingRequest;
import com.NewEraLogistics.NewEraLogistics.entity.Shipment;
import com.NewEraLogistics.NewEraLogistics.entity.ShipmentTrackingHistory;
import com.NewEraLogistics.NewEraLogistics.enums.ShipmentStatus;
import com.NewEraLogistics.NewEraLogistics.exception.InvalidStatusTransitionException;
import com.NewEraLogistics.NewEraLogistics.exception.ResourceNotFoundException;
import com.NewEraLogistics.NewEraLogistics.repository.ShipmentRepository;
import com.NewEraLogistics.NewEraLogistics.repository.ShipmentTrackingHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShipmentServiceTest {

    @Mock
    private ShipmentRepository shipmentRepository;

    @Mock
    private ShipmentTrackingHistoryRepository historyRepository;

    @Mock
    private TrackingIdGenerator trackingIdGenerator;

    @InjectMocks
    private ShipmentService shipmentService;

    private Shipment sampleShipment;

    @BeforeEach
    void setUp() {
        sampleShipment = Shipment.builder()
                .id(1L)
                .trackingId("NEL-20261221-AB3C9K")
                .customerName("Sharma Traders")
                .phoneNumber("+91 9876543210")
                .source("Mumbai")
                .destination("Delhi")
                .material("Industrial Valves")
                .weight(new BigDecimal("42.50"))
                .currentLocation("Mumbai")
                .status(ShipmentStatus.BOOKED)
                .createdAt(OffsetDateTime.now(ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.now(ZoneOffset.UTC))
                .build();
    }

    @Test
    void createShipmentSetsBookedAndLogsInitialHistory() {
        when(trackingIdGenerator.generate()).thenReturn("NEL-20261221-ZZ99AA");
        when(shipmentRepository.existsByTrackingId("NEL-20261221-ZZ99AA")).thenReturn(false);
        when(shipmentRepository.save(any(Shipment.class))).thenAnswer(inv -> {
            Shipment s = inv.getArgument(0);
            s.setId(10L);
            s.setCreatedAt(OffsetDateTime.now(ZoneOffset.UTC));
            s.setUpdatedAt(OffsetDateTime.now(ZoneOffset.UTC));
            return s;
        });

        CreateShipmentRequest request = new CreateShipmentRequest(
                "  Sharma Traders  ",
                "+91 9876543210",
                "Mumbai",
                "Delhi",
                "Machinery Parts",
                new BigDecimal("18.5"),
                null,
                null
        );

        ShipmentResponse response = shipmentService.createShipment(request);

        assertThat(response.trackingId()).isEqualTo("NEL-20261221-ZZ99AA");
        assertThat(response.status()).isEqualTo(ShipmentStatus.BOOKED);
        assertThat(response.currentLocation()).isEqualTo("Mumbai");
        assertThat(response.customerName()).isEqualTo("Sharma Traders");
        assertThat(response.weight()).isEqualByComparingTo("18.50");

        ArgumentCaptor<ShipmentTrackingHistory> historyCaptor = ArgumentCaptor.forClass(ShipmentTrackingHistory.class);
        verify(historyRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getStatus()).isEqualTo(ShipmentStatus.BOOKED);
        assertThat(historyCaptor.getValue().getLocation()).isEqualTo("Mumbai");
    }

    @Test
    void updateShipmentPreservesTrackingIdStatusAndHistory() {
        when(shipmentRepository.findById(1L)).thenReturn(Optional.of(sampleShipment));
        when(shipmentRepository.save(any(Shipment.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateShipmentRequest request = new UpdateShipmentRequest(
                "Sharma Logistics Pvt Ltd",
                "+91 9000011111",
                "Pune",
                "Jaipur",
                "Updated Material",
                new BigDecimal("55.25")
        );

        ShipmentResponse updated = shipmentService.updateShipment(1L, request);

        assertThat(updated.trackingId()).isEqualTo("NEL-20261221-AB3C9K");
        assertThat(updated.status()).isEqualTo(ShipmentStatus.BOOKED);
        assertThat(updated.customerName()).isEqualTo("Sharma Logistics Pvt Ltd");
        assertThat(updated.source()).isEqualTo("Pune");
        verify(historyRepository, never()).save(any());
    }

    @Test
    void updateTrackingAppendsHistoryAndValidatesTransitions() {
        when(shipmentRepository.findById(1L)).thenReturn(Optional.of(sampleShipment));
        when(shipmentRepository.save(any(Shipment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(historyRepository.findByShipmentIdOrderByUpdatedAtAscIdAsc(1L)).thenReturn(List.of(
                ShipmentTrackingHistory.builder()
                        .id(1L).shipment(sampleShipment).location("Mumbai").status(ShipmentStatus.BOOKED)
                        .description("Booked").updatedAt(OffsetDateTime.now(ZoneOffset.UTC)).build(),
                ShipmentTrackingHistory.builder()
                        .id(2L).shipment(sampleShipment).location("Mumbai Warehouse").status(ShipmentStatus.PICKED_UP)
                        .description("Picked up by carrier").updatedAt(OffsetDateTime.now(ZoneOffset.UTC)).build()
        ));

        UpdateTrackingRequest request = new UpdateTrackingRequest(
                "Mumbai Warehouse",
                ShipmentStatus.PICKED_UP,
                "Picked up by carrier"
        );

        ShipmentDetailResponse detail = shipmentService.updateTracking(1L, request);

        assertThat(detail.status()).isEqualTo(ShipmentStatus.PICKED_UP);
        assertThat(detail.currentLocation()).isEqualTo("Mumbai Warehouse");
        assertThat(detail.history()).hasSize(2);
        verify(historyRepository).save(any(ShipmentTrackingHistory.class));
    }

    @Test
    void updateTrackingRejectsInvalidTransition() {
        when(shipmentRepository.findById(1L)).thenReturn(Optional.of(sampleShipment));

        UpdateTrackingRequest request = new UpdateTrackingRequest(
                "Delhi",
                ShipmentStatus.DELIVERED,
                "Attempting invalid jump"
        );

        assertThatThrownBy(() -> shipmentService.updateTracking(1L, request))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("BOOKED")
                .hasMessageContaining("DELIVERED");
        verify(historyRepository, never()).save(any());
    }

    @Test
    void cancelShipmentRejectsDeliveredShipment() {
        sampleShipment.setStatus(ShipmentStatus.DELIVERED);
        when(shipmentRepository.findById(1L)).thenReturn(Optional.of(sampleShipment));

        assertThatThrownBy(() -> shipmentService.cancelShipment(1L, new CancelShipmentRequest("Delhi", "Too late")))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("Delivered shipments cannot be cancelled");
        verify(historyRepository, never()).save(any());
    }

    @Test
    void cancelShipmentUpdatesStatusAndLogsHistory() {
        when(shipmentRepository.findById(1L)).thenReturn(Optional.of(sampleShipment));
        when(shipmentRepository.save(any(Shipment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(historyRepository.findByShipmentIdOrderByUpdatedAtAscIdAsc(1L)).thenReturn(List.of());

        ShipmentDetailResponse result = shipmentService.cancelShipment(
                1L,
                new CancelShipmentRequest("Mumbai Hub", "Customer requested cancellation")
        );

        assertThat(result.status()).isEqualTo(ShipmentStatus.CANCELLED);
        assertThat(result.currentLocation()).isEqualTo("Mumbai Hub");
        verify(historyRepository).save(any(ShipmentTrackingHistory.class));
    }

    @Test
    void publicTrackingLookupReturnsOnlyPublicFields() {
        when(shipmentRepository.findByTrackingIdIgnoreCase("NEL-20261221-AB3C9K"))
                .thenReturn(Optional.of(sampleShipment));
        when(historyRepository.findByShipmentIdOrderByUpdatedAtAscIdAsc(1L)).thenReturn(List.of(
                ShipmentTrackingHistory.builder()
                        .id(1L).shipment(sampleShipment).location("Mumbai").status(ShipmentStatus.BOOKED)
                        .description("Booked").updatedAt(OffsetDateTime.now(ZoneOffset.UTC)).build()
        ));

        PublicShipmentTrackingResponse response = shipmentService.getPublicTracking("NEL-20261221-AB3C9K");

        assertThat(response.trackingId()).isEqualTo("NEL-20261221-AB3C9K");
        assertThat(response.customerName()).isEqualTo("Sharma Traders");
        assertThat(response.trackingHistory()).hasSize(1);
    }

    @Test
    void publicTrackingLookupThrowsNotFound() {
        when(shipmentRepository.findByTrackingIdIgnoreCase("NEL-00000000-XXXXXX")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> shipmentService.getPublicTracking("NEL-00000000-XXXXXX"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void dashboardAggregatesGroupedStatusCounts() {
        ShipmentRepository.StatusCountProjection booked = mock(ShipmentRepository.StatusCountProjection.class);
        when(booked.getStatus()).thenReturn(ShipmentStatus.BOOKED);
        when(booked.getTotal()).thenReturn(3L);

        ShipmentRepository.StatusCountProjection delivered = mock(ShipmentRepository.StatusCountProjection.class);
        when(delivered.getStatus()).thenReturn(ShipmentStatus.DELIVERED);
        when(delivered.getTotal()).thenReturn(5L);

        when(shipmentRepository.countGroupedByStatus()).thenReturn(List.of(booked, delivered));
        when(shipmentRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(sampleShipment)));

        DashboardResponse dashboard = shipmentService.getDashboardStats();

        assertThat(dashboard.totalShipments()).isEqualTo(8L);
        assertThat(dashboard.bookedShipments()).isEqualTo(3L);
        assertThat(dashboard.deliveredShipments()).isEqualTo(5L);
        assertThat(dashboard.recentShipments()).hasSize(1);
    }
}
