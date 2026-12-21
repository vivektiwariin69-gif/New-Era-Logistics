package com.NewEraLogistics.NewEraLogistics.enums;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Represents the lifecycle states of a shipment and enforces valid status transitions.
 */
public enum ShipmentStatus {

    BOOKED("Booked"),
    PICKED_UP("Picked Up"),
    IN_TRANSIT("In Transit"),
    ARRIVED_AT_HUB("Arrived at Hub"),
    OUT_FOR_DELIVERY("Out for Delivery"),
    DELIVERED("Delivered"),
    DELAYED("Delayed"),
    CANCELLED("Cancelled"),
    FAILED_DELIVERY("Failed Delivery"),
    RETURNED("Returned");

    private static final Set<ShipmentStatus> TERMINAL_STATES =
            Collections.unmodifiableSet(EnumSet.of(DELIVERED, CANCELLED, RETURNED));

    private static final Map<ShipmentStatus, Set<ShipmentStatus>> BASE_TRANSITIONS;

    static {
        Map<ShipmentStatus, Set<ShipmentStatus>> map = new EnumMap<>(ShipmentStatus.class);
        map.put(BOOKED, EnumSet.of(PICKED_UP, DELAYED, CANCELLED));
        map.put(PICKED_UP, EnumSet.of(IN_TRANSIT, ARRIVED_AT_HUB, DELAYED, CANCELLED));
        map.put(IN_TRANSIT, EnumSet.of(ARRIVED_AT_HUB, OUT_FOR_DELIVERY, DELAYED, CANCELLED));
        map.put(ARRIVED_AT_HUB, EnumSet.of(IN_TRANSIT, OUT_FOR_DELIVERY, DELAYED, CANCELLED));
        map.put(OUT_FOR_DELIVERY, EnumSet.of(DELIVERED, FAILED_DELIVERY, DELAYED, CANCELLED));
        map.put(FAILED_DELIVERY, EnumSet.of(OUT_FOR_DELIVERY, ARRIVED_AT_HUB, RETURNED, DELAYED, CANCELLED));
        map.put(DELAYED, EnumSet.of(DELAYED, CANCELLED));
        map.put(DELIVERED, EnumSet.noneOf(ShipmentStatus.class));
        map.put(CANCELLED, EnumSet.noneOf(ShipmentStatus.class));
        map.put(RETURNED, EnumSet.noneOf(ShipmentStatus.class));
        BASE_TRANSITIONS = Collections.unmodifiableMap(map);
    }

    private final String displayName;

    ShipmentStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isTerminal() {
        return TERMINAL_STATES.contains(this);
    }

    public boolean canCancel() {
        return !isTerminal();
    }

    /**
     * Resolves all valid target statuses from {@code this} status.
     * <p>
     * When the current status is {@link #DELAYED}, the shipment's previous non-delayed status
     * is used so that a delay never destroys prior shipment progress.
     * For non-terminal states, keeping the same status is allowed so admins can record
     * location/progress updates without changing the phase.
     *
     * @param lastNonDelayedStatus the most recent non-DELAYED status in history (nullable)
     * @return immutable list of allowed target statuses in display order
     */
    public Set<ShipmentStatus> getAllowedNextStatuses(ShipmentStatus lastNonDelayedStatus) {
        if (this.isTerminal()) {
            return Collections.emptySet();
        }

        EnumSet<ShipmentStatus> allowed = EnumSet.noneOf(ShipmentStatus.class);
        // Allow location/note update while staying in the same non-terminal status
        allowed.add(this);

        if (this == DELAYED) {
            ShipmentStatus resumeBase = (lastNonDelayedStatus == null || lastNonDelayedStatus == DELAYED || lastNonDelayedStatus.isTerminal())
                    ? BOOKED
                    : lastNonDelayedStatus;
            // Allow resuming to the previous progress status itself or any of its valid next states
            allowed.add(resumeBase);
            allowed.addAll(BASE_TRANSITIONS.getOrDefault(resumeBase, Collections.emptySet()));
        } else {
            allowed.addAll(BASE_TRANSITIONS.getOrDefault(this, Collections.emptySet()));
        }

        return Collections.unmodifiableSet(allowed);
    }

    public boolean canTransitionTo(ShipmentStatus target, ShipmentStatus lastNonDelayedStatus) {
        if (target == null) {
            return false;
        }
        return getAllowedNextStatuses(lastNonDelayedStatus).contains(target);
    }

    public List<ShipmentStatus> getAllowedNextStatusList(ShipmentStatus lastNonDelayedStatus) {
        return List.copyOf(getAllowedNextStatuses(lastNonDelayedStatus));
    }
}
