package com.NewEraLogistics.NewEraLogistics.service;

import com.NewEraLogistics.NewEraLogistics.dto.CancelShipmentRequest;
import com.NewEraLogistics.NewEraLogistics.dto.CreateShipmentRequest;
import com.NewEraLogistics.NewEraLogistics.dto.DashboardResponse;
import com.NewEraLogistics.NewEraLogistics.dto.PagedResponse;
import com.NewEraLogistics.NewEraLogistics.dto.PublicShipmentTrackingResponse;
import com.NewEraLogistics.NewEraLogistics.dto.PublicShipmentTrackingResponse.PublicTrackingEventResponse;
import com.NewEraLogistics.NewEraLogistics.dto.ShipmentDetailResponse;
import com.NewEraLogistics.NewEraLogistics.dto.ShipmentDetailResponse.StatusOptionResponse;
import com.NewEraLogistics.NewEraLogistics.dto.ShipmentResponse;
import com.NewEraLogistics.NewEraLogistics.dto.TrackingHistoryResponse;
import com.NewEraLogistics.NewEraLogistics.dto.UpdateShipmentRequest;
import com.NewEraLogistics.NewEraLogistics.dto.UpdateTrackingRequest;
import com.NewEraLogistics.NewEraLogistics.entity.Shipment;
import com.NewEraLogistics.NewEraLogistics.entity.ShipmentTrackingHistory;
import com.NewEraLogistics.NewEraLogistics.enums.ShipmentStatus;
import com.NewEraLogistics.NewEraLogistics.exception.ApiException;
import com.NewEraLogistics.NewEraLogistics.exception.DuplicateResourceException;
import com.NewEraLogistics.NewEraLogistics.exception.InvalidStatusTransitionException;
import com.NewEraLogistics.NewEraLogistics.exception.ResourceNotFoundException;
import com.NewEraLogistics.NewEraLogistics.repository.ShipmentRepository;
import com.NewEraLogistics.NewEraLogistics.repository.ShipmentTrackingHistoryRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ShipmentService {

    private static final int MAX_TRACKING_ID_ATTEMPTS = 10;
    private static final int RECENT_SHIPMENTS_LIMIT = 8;
    private static final int MAX_PAGE_SIZE = 100;

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt",
            "updatedAt",
            "trackingId",
            "customerName",
            "status",
            "weight"
    );

    private final ShipmentRepository shipmentRepository;
    private final ShipmentTrackingHistoryRepository historyRepository;
    private final TrackingIdGenerator trackingIdGenerator;

    @Transactional
    public ShipmentResponse createShipment(CreateShipmentRequest request) {
        String source = clean(request.source());
        String initialLocation = isBlank(request.initialLocation())
                ? source
                : clean(request.initialLocation());
        String bookingNote = isBlank(request.bookingNote())
                ? "Shipment booked at " + initialLocation + ". Awaiting pickup."
                : clean(request.bookingNote());

        String trackingId = generateUniqueTrackingId();
        BigDecimal normalizedWeight = request.weight().setScale(2, RoundingMode.HALF_UP);

        Shipment shipment = Shipment.builder()
                .trackingId(trackingId)
                .customerName(clean(request.customerName()))
                .phoneNumber(clean(request.phoneNumber()))
                .source(source)
                .destination(clean(request.destination()))
                .material(clean(request.material()))
                .weight(normalizedWeight)
                .currentLocation(initialLocation)
                .status(ShipmentStatus.BOOKED)
                .build();

        Shipment savedShipment = shipmentRepository.save(shipment);

        ShipmentTrackingHistory initialHistory = ShipmentTrackingHistory.builder()
                .shipment(savedShipment)
                .location(initialLocation)
                .status(ShipmentStatus.BOOKED)
                .description(bookingNote)
                .updatedAt(savedShipment.getCreatedAt() != null
                        ? savedShipment.getCreatedAt()
                        : OffsetDateTime.now(ZoneOffset.UTC))
                .build();

        historyRepository.save(initialHistory);
        log.info("Created shipment {} with tracking ID {}", savedShipment.getId(), savedShipment.getTrackingId());

        return toShipmentResponse(savedShipment);
    }

    @Transactional(readOnly = true)
    public PagedResponse<ShipmentResponse> getShipments(
            String search,
            ShipmentStatus status,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        String safeSortBy = (sortBy != null && ALLOWED_SORT_FIELDS.contains(sortBy)) ? sortBy : "createdAt";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;

        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(direction, safeSortBy));
        String normalizedSearch = isBlank(search) ? null : search.trim();

        Specification<Shipment> spec = buildSearchSpecification(normalizedSearch, status);
        Page<Shipment> result = shipmentRepository.findAll(spec, pageable);
        List<ShipmentResponse> content = result.getContent().stream()
                .map(this::toShipmentResponse)
                .toList();

        return new PagedResponse<>(
                content,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast()
        );
    }

    @Transactional(readOnly = true)
    public ShipmentDetailResponse getShipmentById(Long id) {
        Shipment shipment = findShipmentOrThrow(id);
        return buildShipmentDetail(shipment);
    }

    @Transactional
    public ShipmentResponse updateShipment(Long id, UpdateShipmentRequest request) {
        Shipment shipment = findShipmentOrThrow(id);

        shipment.setCustomerName(clean(request.customerName()));
        shipment.setPhoneNumber(clean(request.phoneNumber()));
        shipment.setSource(clean(request.source()));
        shipment.setDestination(clean(request.destination()));
        shipment.setMaterial(clean(request.material()));
        shipment.setWeight(request.weight().setScale(2, RoundingMode.HALF_UP));

        // Tracking ID, status, current location, and tracking history are intentionally untouched here.
        Shipment updated = shipmentRepository.save(shipment);
        return toShipmentResponse(updated);
    }

    @Transactional
    public ShipmentDetailResponse updateTracking(Long id, UpdateTrackingRequest request) {
        Shipment shipment = findShipmentOrThrow(id);
        ShipmentStatus currentStatus = shipment.getStatus();
        ShipmentStatus targetStatus = request.status();

        if (currentStatus.isTerminal()) {
            throw new InvalidStatusTransitionException(
                    String.format(
                            "Shipment %s is in terminal status '%s' and cannot be updated further.",
                            shipment.getTrackingId(),
                            currentStatus.getDisplayName()
                    )
            );
        }

        ShipmentStatus lastNonDelayed = resolveLastNonDelayedStatus(shipment);
        if (!currentStatus.canTransitionTo(targetStatus, lastNonDelayed)) {
            String allowedList = currentStatus.getAllowedNextStatusList(lastNonDelayed).stream()
                    .map(ShipmentStatus::name)
                    .collect(Collectors.joining(", "));
            throw new InvalidStatusTransitionException(
                    String.format(
                            "Invalid status transition from '%s' to '%s'. Allowed statuses: %s.",
                            currentStatus.name(),
                            targetStatus.name(),
                            allowedList
                    )
            );
        }

        String location = clean(request.location());
        String description = clean(request.description());

        shipment.setCurrentLocation(location);
        shipment.setStatus(targetStatus);
        Shipment saved = shipmentRepository.save(shipment);

        ShipmentTrackingHistory historyEntry = ShipmentTrackingHistory.builder()
                .shipment(saved)
                .location(location)
                .status(targetStatus)
                .description(description)
                .updatedAt(OffsetDateTime.now(ZoneOffset.UTC))
                .build();

        historyRepository.save(historyEntry);
        log.info(
                "Updated tracking for {} from {} to {} at {}",
                saved.getTrackingId(),
                currentStatus,
                targetStatus,
                location
        );

        return buildShipmentDetail(saved);
    }

    @Transactional
    public ShipmentDetailResponse cancelShipment(Long id, CancelShipmentRequest request) {
        Shipment shipment = findShipmentOrThrow(id);
        ShipmentStatus currentStatus = shipment.getStatus();

        if (currentStatus == ShipmentStatus.DELIVERED) {
            throw new InvalidStatusTransitionException("Delivered shipments cannot be cancelled.");
        }
        if (currentStatus == ShipmentStatus.CANCELLED) {
            throw new InvalidStatusTransitionException("Shipment is already cancelled.");
        }
        if (!currentStatus.canCancel()) {
            throw new InvalidStatusTransitionException(
                    String.format("Shipments in '%s' status cannot be cancelled.", currentStatus.getDisplayName())
            );
        }

        String location = (request != null && !isBlank(request.location()))
                ? clean(request.location())
                : shipment.getCurrentLocation();
        String reason = (request != null && !isBlank(request.reason()))
                ? clean(request.reason())
                : "Shipment cancelled by administrator.";

        shipment.setCurrentLocation(location);
        shipment.setStatus(ShipmentStatus.CANCELLED);
        Shipment saved = shipmentRepository.save(shipment);

        ShipmentTrackingHistory cancelHistory = ShipmentTrackingHistory.builder()
                .shipment(saved)
                .location(location)
                .status(ShipmentStatus.CANCELLED)
                .description(reason)
                .updatedAt(OffsetDateTime.now(ZoneOffset.UTC))
                .build();

        historyRepository.save(cancelHistory);
        log.info("Cancelled shipment {}", saved.getTrackingId());

        return buildShipmentDetail(saved);
    }

    @Transactional(readOnly = true)
    public List<TrackingHistoryResponse> getTrackingHistory(Long id) {
        findShipmentOrThrow(id);
        return historyRepository.findByShipmentIdOrderByUpdatedAtAscIdAsc(id).stream()
                .map(this::toHistoryResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PublicShipmentTrackingResponse getPublicTracking(String rawTrackingId) {
        String trackingId = clean(rawTrackingId);
        if (isBlank(trackingId) || trackingId.length() > 40) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please enter a valid tracking ID.");
        }

        Shipment shipment = shipmentRepository.findByTrackingIdIgnoreCase(trackingId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No shipment found with tracking ID '" + trackingId + "'."
                ));

        List<PublicTrackingEventResponse> events = historyRepository
                .findByShipmentIdOrderByUpdatedAtAscIdAsc(shipment.getId())
                .stream()
                .map(entry -> new PublicTrackingEventResponse(
                        entry.getLocation(),
                        entry.getStatus(),
                        entry.getStatus().getDisplayName(),
                        entry.getDescription(),
                        entry.getUpdatedAt()
                ))
                .toList();

        return new PublicShipmentTrackingResponse(
                shipment.getTrackingId(),
                shipment.getCustomerName(),
                shipment.getSource(),
                shipment.getDestination(),
                shipment.getMaterial(),
                shipment.getWeight(),
                shipment.getCurrentLocation(),
                shipment.getStatus(),
                shipment.getStatus().getDisplayName(),
                shipment.getCreatedAt(),
                shipment.getUpdatedAt(),
                events
        );
    }

    @Transactional(readOnly = true)
    public DashboardResponse getDashboardStats() {
        Map<ShipmentStatus, Long> counts = new EnumMap<>(ShipmentStatus.class);
        for (ShipmentStatus status : ShipmentStatus.values()) {
            counts.put(status, 0L);
        }

        long total = 0L;
        for (ShipmentRepository.StatusCountProjection projection : shipmentRepository.countGroupedByStatus()) {
            counts.put(projection.getStatus(), projection.getTotal());
            total += projection.getTotal();
        }

        List<ShipmentResponse> recent = shipmentRepository
                .findAll(PageRequest.of(0, RECENT_SHIPMENTS_LIMIT, Sort.by(Sort.Direction.DESC, "createdAt")))
                .getContent()
                .stream()
                .map(this::toShipmentResponse)
                .toList();

        return new DashboardResponse(
                total,
                counts.get(ShipmentStatus.BOOKED),
                counts.get(ShipmentStatus.PICKED_UP),
                counts.get(ShipmentStatus.IN_TRANSIT),
                counts.get(ShipmentStatus.ARRIVED_AT_HUB),
                counts.get(ShipmentStatus.OUT_FOR_DELIVERY),
                counts.get(ShipmentStatus.DELIVERED),
                counts.get(ShipmentStatus.DELAYED),
                counts.get(ShipmentStatus.CANCELLED),
                counts.get(ShipmentStatus.FAILED_DELIVERY),
                counts.get(ShipmentStatus.RETURNED),
                recent
        );
    }

    private ShipmentDetailResponse buildShipmentDetail(Shipment shipment) {
        List<TrackingHistoryResponse> history = historyRepository
                .findByShipmentIdOrderByUpdatedAtAscIdAsc(shipment.getId())
                .stream()
                .map(this::toHistoryResponse)
                .toList();

        ShipmentStatus lastNonDelayed = resolveLastNonDelayedStatusFromList(shipment, history);
        List<StatusOptionResponse> allowedOptions = shipment.getStatus()
                .getAllowedNextStatusList(lastNonDelayed)
                .stream()
                .map(s -> new StatusOptionResponse(s, s.getDisplayName()))
                .toList();

        return new ShipmentDetailResponse(
                shipment.getId(),
                shipment.getTrackingId(),
                shipment.getCustomerName(),
                shipment.getPhoneNumber(),
                shipment.getSource(),
                shipment.getDestination(),
                shipment.getMaterial(),
                shipment.getWeight(),
                shipment.getCurrentLocation(),
                shipment.getStatus(),
                shipment.getStatus().getDisplayName(),
                shipment.getStatus().isTerminal(),
                shipment.getStatus().canCancel(),
                lastNonDelayed,
                allowedOptions,
                shipment.getCreatedAt(),
                shipment.getUpdatedAt(),
                history
        );
    }

    private ShipmentStatus resolveLastNonDelayedStatus(Shipment shipment) {
        if (shipment.getStatus() != ShipmentStatus.DELAYED) {
            return shipment.getStatus();
        }
        return historyRepository
                .findTopByShipmentIdAndStatusNotOrderByUpdatedAtDescIdDesc(shipment.getId(), ShipmentStatus.DELAYED)
                .map(ShipmentTrackingHistory::getStatus)
                .orElse(ShipmentStatus.BOOKED);
    }

    private ShipmentStatus resolveLastNonDelayedStatusFromList(
            Shipment shipment,
            List<TrackingHistoryResponse> history
    ) {
        if (shipment.getStatus() != ShipmentStatus.DELAYED) {
            return shipment.getStatus();
        }
        for (int i = history.size() - 1; i >= 0; i--) {
            ShipmentStatus status = history.get(i).status();
            if (status != ShipmentStatus.DELAYED) {
                return status;
            }
        }
        return ShipmentStatus.BOOKED;
    }

    private Specification<Shipment> buildSearchSpecification(String search, ShipmentStatus status) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            if (search != null) {
                String escaped = search.toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\")
                        .replace("%", "\\%")
                        .replace("_", "\\_");
                String pattern = "%" + escaped + "%";
                Predicate trackingMatch = cb.like(cb.lower(root.get("trackingId")), pattern, '\\');
                Predicate customerMatch = cb.like(cb.lower(root.get("customerName")), pattern, '\\');
                predicates.add(cb.or(trackingMatch, customerMatch));
            }

            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Shipment findShipmentOrThrow(Long id) {
        return shipmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Shipment with ID " + id + " was not found."));
    }

    private String generateUniqueTrackingId() {
        for (int attempt = 0; attempt < MAX_TRACKING_ID_ATTEMPTS; attempt++) {
            String candidate = trackingIdGenerator.generate();
            if (!shipmentRepository.existsByTrackingId(candidate)) {
                return candidate;
            }
        }
        throw new DuplicateResourceException("Unable to generate a unique tracking ID. Please try again.");
    }

    private ShipmentResponse toShipmentResponse(Shipment shipment) {
        return new ShipmentResponse(
                shipment.getId(),
                shipment.getTrackingId(),
                shipment.getCustomerName(),
                shipment.getPhoneNumber(),
                shipment.getSource(),
                shipment.getDestination(),
                shipment.getMaterial(),
                shipment.getWeight(),
                shipment.getCurrentLocation(),
                shipment.getStatus(),
                shipment.getStatus().getDisplayName(),
                shipment.getStatus().isTerminal(),
                shipment.getStatus().canCancel(),
                shipment.getCreatedAt(),
                shipment.getUpdatedAt()
        );
    }

    private TrackingHistoryResponse toHistoryResponse(ShipmentTrackingHistory entry) {
        return new TrackingHistoryResponse(
                entry.getId(),
                entry.getLocation(),
                entry.getStatus(),
                entry.getStatus().getDisplayName(),
                entry.getDescription(),
                entry.getUpdatedAt()
        );
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private String clean(String value) {
        return value == null ? null : value.trim();
    }
}
