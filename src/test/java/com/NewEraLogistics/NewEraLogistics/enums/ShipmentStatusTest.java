package com.NewEraLogistics.NewEraLogistics.enums;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ShipmentStatusTest {

    @Test
    void bookedTransitionsAreSensible() {
        assertThat(ShipmentStatus.BOOKED.canTransitionTo(ShipmentStatus.PICKED_UP, ShipmentStatus.BOOKED)).isTrue();
        assertThat(ShipmentStatus.BOOKED.canTransitionTo(ShipmentStatus.DELAYED, ShipmentStatus.BOOKED)).isTrue();
        assertThat(ShipmentStatus.BOOKED.canTransitionTo(ShipmentStatus.CANCELLED, ShipmentStatus.BOOKED)).isTrue();
        assertThat(ShipmentStatus.BOOKED.canTransitionTo(ShipmentStatus.BOOKED, ShipmentStatus.BOOKED)).isTrue();
        assertThat(ShipmentStatus.BOOKED.canTransitionTo(ShipmentStatus.DELIVERED, ShipmentStatus.BOOKED)).isFalse();
        assertThat(ShipmentStatus.BOOKED.canTransitionTo(ShipmentStatus.OUT_FOR_DELIVERY, ShipmentStatus.BOOKED)).isFalse();
    }

    @Test
    void inTransitAndOutForDeliveryTransitions() {
        assertThat(ShipmentStatus.PICKED_UP.canTransitionTo(ShipmentStatus.IN_TRANSIT, ShipmentStatus.PICKED_UP)).isTrue();
        assertThat(ShipmentStatus.IN_TRANSIT.canTransitionTo(ShipmentStatus.ARRIVED_AT_HUB, ShipmentStatus.IN_TRANSIT)).isTrue();
        assertThat(ShipmentStatus.IN_TRANSIT.canTransitionTo(ShipmentStatus.OUT_FOR_DELIVERY, ShipmentStatus.IN_TRANSIT)).isTrue();
        assertThat(ShipmentStatus.OUT_FOR_DELIVERY.canTransitionTo(ShipmentStatus.DELIVERED, ShipmentStatus.OUT_FOR_DELIVERY)).isTrue();
        assertThat(ShipmentStatus.OUT_FOR_DELIVERY.canTransitionTo(ShipmentStatus.FAILED_DELIVERY, ShipmentStatus.OUT_FOR_DELIVERY)).isTrue();
        assertThat(ShipmentStatus.IN_TRANSIT.canTransitionTo(ShipmentStatus.DELIVERED, ShipmentStatus.IN_TRANSIT)).isFalse();
    }

    @Test
    void delayedPreservesPreviousProgress() {
        Set<ShipmentStatus> fromDelayedInTransit = ShipmentStatus.DELAYED.getAllowedNextStatuses(ShipmentStatus.IN_TRANSIT);
        assertThat(fromDelayedInTransit).contains(
                ShipmentStatus.DELAYED,
                ShipmentStatus.IN_TRANSIT,
                ShipmentStatus.ARRIVED_AT_HUB,
                ShipmentStatus.OUT_FOR_DELIVERY,
                ShipmentStatus.CANCELLED
        );
        assertThat(fromDelayedInTransit).doesNotContain(ShipmentStatus.BOOKED, ShipmentStatus.DELIVERED);

        Set<ShipmentStatus> fromDelayedBooked = ShipmentStatus.DELAYED.getAllowedNextStatuses(ShipmentStatus.BOOKED);
        assertThat(fromDelayedBooked).contains(ShipmentStatus.PICKED_UP, ShipmentStatus.BOOKED, ShipmentStatus.CANCELLED);
        assertThat(fromDelayedBooked).doesNotContain(ShipmentStatus.OUT_FOR_DELIVERY, ShipmentStatus.DELIVERED);
    }

    @Test
    void terminalStatesRejectAllTransitionsAndCancellation() {
        assertThat(ShipmentStatus.DELIVERED.isTerminal()).isTrue();
        assertThat(ShipmentStatus.CANCELLED.isTerminal()).isTrue();
        assertThat(ShipmentStatus.RETURNED.isTerminal()).isTrue();

        assertThat(ShipmentStatus.DELIVERED.canCancel()).isFalse();
        assertThat(ShipmentStatus.CANCELLED.canCancel()).isFalse();
        assertThat(ShipmentStatus.DELIVERED.getAllowedNextStatuses(ShipmentStatus.OUT_FOR_DELIVERY)).isEmpty();
        assertThat(ShipmentStatus.CANCELLED.getAllowedNextStatuses(ShipmentStatus.BOOKED)).isEmpty();
    }
}
