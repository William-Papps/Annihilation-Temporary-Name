package me.jadehypixel.annihilation.classes.lifecycle;

import java.util.EnumSet;
import java.util.Set;

/**
 * Declares which lifecycle boundary owns cleanup for a runtime resource.
 */
public enum ResourceLifetime {
    ABILITY(EnumSet.allOf(UnequipReason.class)),
    LIFE(EnumSet.allOf(UnequipReason.class)),
    ACTIVE_CLASS(EnumSet.of(
            UnequipReason.DEATH,
            UnequipReason.CLASS_CHANGE,
            UnequipReason.DISCONNECT,
            UnequipReason.ROUND_END,
            UnequipReason.PLUGIN_DISABLE,
            UnequipReason.ADMIN_RESET)),
    ROUND(EnumSet.of(
            UnequipReason.ROUND_END,
            UnequipReason.PLUGIN_DISABLE,
            UnequipReason.ADMIN_RESET)),
    MANUAL(EnumSet.of(
            UnequipReason.PLUGIN_DISABLE,
            UnequipReason.ADMIN_RESET));

    private final Set<UnequipReason> expiryReasons;

    ResourceLifetime(Set<UnequipReason> expiryReasons) {
        this.expiryReasons = Set.copyOf(expiryReasons);
    }

    public boolean expiresOn(UnequipReason reason) {
        return expiryReasons.contains(reason);
    }
}
