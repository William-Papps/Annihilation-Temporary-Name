package dev.annihilation.anticheat.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GrimPreventionPolicyTest {
    private static final BridgeConfiguration.PreventionSettings ENABLED =
            new BridgeConfiguration.PreventionSettings(true, true);

    @Test
    void allowsOnlyConfiguredReachAndFastBreakNativeHandling() {
        assertTrue(GrimPreventionPolicy.allowsNativeFlag(
                DetectionFamily.REACH, ENABLED));
        assertTrue(GrimPreventionPolicy.allowsNativeFlag(
                DetectionFamily.FAST_BREAK, ENABLED));
        assertFalse(GrimPreventionPolicy.allowsNativeFlag(
                DetectionFamily.MOVEMENT, ENABLED));
        assertFalse(GrimPreventionPolicy.allowsNativeFlag(
                DetectionFamily.REACH,
                new BridgeConfiguration.PreventionSettings(false, true)));
    }

    @Test
    void deniesPacketModificationToEveryOtherCheck() {
        assertTrue(GrimPreventionPolicy.allowsPacketModification(
                "Reach", ENABLED));
        assertTrue(GrimPreventionPolicy.allowsPacketModification(
                "FastBreak", ENABLED));
        assertFalse(GrimPreventionPolicy.allowsPacketModification(
                "Simulation", ENABLED));
        assertFalse(GrimPreventionPolicy.allowsPacketModification(
                "NoFall", ENABLED));
    }

    @Test
    void mapsPinnedConfigNameExceptionsToPermissionIds() {
        assertEquals("knockback",
                GrimPreventionPolicy.permissionId("AntiKB"));
        assertEquals("explosion",
                GrimPreventionPolicy.permissionId("AntiExplosion"));
        assertEquals("timera",
                GrimPreventionPolicy.permissionId("Timer"));
        assertEquals("reach",
                GrimPreventionPolicy.permissionId("Reach"));
    }
}
