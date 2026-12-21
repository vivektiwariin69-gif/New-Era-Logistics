package com.NewEraLogistics.NewEraLogistics.service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class TrackingIdGeneratorTest {

    private static final Pattern TRACKING_ID_PATTERN = Pattern.compile("^NEL-\\d{8}-[A-HJ-NP-Z2-9]{6}$");

    @Test
    void generatesValidUniqueTrackingIds() {
        TrackingIdGenerator generator = new TrackingIdGenerator();
        Set<String> seen = new HashSet<>();

        for (int i = 0; i < 500; i++) {
            String trackingId = generator.generate();
            assertThat(trackingId).matches(TRACKING_ID_PATTERN);
            seen.add(trackingId);
        }

        assertThat(seen).hasSize(500);
    }
}
