package me.jadehypixel.annihilation.combat.logout;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;

import java.time.Duration;
import java.util.Objects;

/** Typed live configuration for combat-logout bodies. */
public record CombatLogoutSettings(
        boolean enabled,
        Duration lifetime,
        boolean restrictedRejoinEnabled,
        double enemyNexusRadius
) {
    public CombatLogoutSettings {
        Objects.requireNonNull(lifetime, "lifetime");
        if (lifetime.isNegative() || lifetime.isZero()) {
            throw new IllegalArgumentException(
                    "combat logout lifetime must be positive");
        }
        if (!Double.isFinite(enemyNexusRadius)
                || enemyNexusRadius < 0.0D) {
            throw new IllegalArgumentException(
                    "enemy Nexus radius must be finite and non-negative");
        }
    }

    public static CombatLogoutSettings from(
            ConfigurationSnapshot snapshot
    ) {
        ConfigurationDocument combat = Objects.requireNonNull(
                snapshot, "snapshot").require("combat.yml");
        return new CombatLogoutSettings(
                combat.bool("combat-logout.enabled"),
                Duration.ofMillis(Math.round(
                        combat.decimal(
                                "combat-logout.lifetime-seconds")
                                * 1_000.0D)),
                combat.bool(
                        "combat-logout.restricted-rejoin.enabled"),
                combat.decimal(
                        "combat-logout.restricted-rejoin.enemy-nexus-radius"));
    }
}
