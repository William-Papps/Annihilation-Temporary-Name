package dev.annihilation.anticheat.common.alert;

/** Pure permission/preference decision shared by the Paper adapter and unit tests. */
public final class StaffAlertAccess {
    private StaffAlertAccess() {
    }

    public static boolean shouldReceive(boolean hasPermission, boolean locallyDisabled) {
        return hasPermission && !locallyDisabled;
    }
}
