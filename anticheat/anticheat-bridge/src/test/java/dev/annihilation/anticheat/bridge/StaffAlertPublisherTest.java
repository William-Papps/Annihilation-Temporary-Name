package dev.annihilation.anticheat.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StaffAlertPublisherTest {
    @Test
    void checkNamesExplainTheObservedActivityInPlainLanguage() {
        assertEquals("Unusual Movement",
                StaffAlertPublisher.friendlyCheck("grim_simulation"));
        assertEquals("Possible Extended Reach",
                StaffAlertPublisher.friendlyCheck("grim_reach"));
        assertEquals("Possible Fast Breaking",
                StaffAlertPublisher.friendlyCheck("grim_fastbreak"));
        assertEquals("Alert Connection Test",
                StaffAlertPublisher.friendlyCheck("bridge_test"));
    }
}
