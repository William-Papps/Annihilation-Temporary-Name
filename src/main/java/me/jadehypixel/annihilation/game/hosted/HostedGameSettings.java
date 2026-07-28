package me.jadehypixel.annihilation.game.hosted;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;
import me.jadehypixel.annihilation.game.instance.GameVisibility;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

/** Validated creation and lifecycle limits for Hosted game lobbies. */
public record HostedGameSettings(
        boolean enabled,
        int maximumActiveGlobal,
        int maximumPerPlayer,
        Duration creationCooldown,
        Duration draftExpiry,
        GameVisibility defaultVisibility,
        Duration hostReconnectGrace,
        Duration abandonmentGrace,
        int minimumNexusHealth,
        int maximumNexusHealth,
        int defaultNexusHealth,
        KitBanMode defaultKitBanMode,
        int defaultBansPerTeam,
        int maximumBansPerTeam,
        boolean defaultAllowLateJoining
) {
    public HostedGameSettings {
        if (maximumActiveGlobal < 1) {
            throw new IllegalArgumentException(
                    "maximumActiveGlobal must be positive");
        }
        if (maximumPerPlayer < 1
                || maximumPerPlayer > maximumActiveGlobal) {
            throw new IllegalArgumentException(
                    "maximumPerPlayer must be from 1 to maximumActiveGlobal");
        }
        creationCooldown = requireNonNegative(
                creationCooldown, "creationCooldown");
        draftExpiry = requirePositive(draftExpiry, "draftExpiry");
        defaultVisibility = Objects.requireNonNull(
                defaultVisibility, "defaultVisibility");
        hostReconnectGrace = requirePositive(
                hostReconnectGrace, "hostReconnectGrace");
        abandonmentGrace = requirePositive(
                abandonmentGrace, "abandonmentGrace");
        if (minimumNexusHealth < 1
                || maximumNexusHealth < minimumNexusHealth) {
            throw new IllegalArgumentException(
                    "Nexus health bounds are invalid");
        }
        if (defaultNexusHealth < minimumNexusHealth
                || defaultNexusHealth > maximumNexusHealth) {
            throw new IllegalArgumentException(
                    "Default Nexus health is outside its configured bounds");
        }
        defaultKitBanMode = Objects.requireNonNull(
                defaultKitBanMode, "defaultKitBanMode");
        if (defaultBansPerTeam < 1
                || maximumBansPerTeam < defaultBansPerTeam) {
            throw new IllegalArgumentException(
                    "Kit-ban limits are invalid");
        }
    }

    public HostedGameSettings(
            boolean enabled,
            int maximumActiveGlobal,
            int maximumPerPlayer,
            Duration creationCooldown,
            Duration draftExpiry,
            GameVisibility defaultVisibility,
            Duration hostReconnectGrace,
            Duration abandonmentGrace
    ) {
        this(
                enabled, maximumActiveGlobal, maximumPerPlayer,
                creationCooldown, draftExpiry, defaultVisibility,
                hostReconnectGrace, abandonmentGrace,
                1, 1000, 75, KitBanMode.TEAM_CAPTAINS,
                1, 5, true);
    }

    public static HostedGameSettings from(ConfigurationSnapshot snapshot) {
        ConfigurationDocument config = Objects.requireNonNull(
                snapshot, "snapshot").require("config.yml");
        String root = "hosted-games.";
        GameVisibility visibility;
        try {
            visibility = GameVisibility.valueOf(
                    config.text(root + "default-visibility")
                            .trim()
                            .toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    root + "default-visibility must be PUBLIC or WHITELISTED",
                    exception);
        }
        KitBanMode banMode;
        try {
            banMode = KitBanMode.valueOf(
                    config.text(root + "kit-bans.default-mode")
                            .trim()
                            .toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    root + "kit-bans.default-mode must be NONE, "
                            + "HOST_SELECTED, or TEAM_CAPTAINS",
                    exception);
        }
        return new HostedGameSettings(
                config.bool(root + "enabled"),
                config.integer(root + "maximum-active-global"),
                config.integer(root + "maximum-per-player"),
                seconds(config, root + "creation-cooldown-seconds"),
                seconds(config, root + "draft-expiry-seconds"),
                visibility,
                seconds(config, root + "host-reconnect-grace-seconds"),
                seconds(config, root + "abandonment-grace-seconds"),
                config.integer(root + "nexus-health.minimum"),
                config.integer(root + "nexus-health.maximum"),
                config.integer(root + "nexus-health.default"),
                banMode,
                config.integer(root + "kit-bans.default-bans-per-team"),
                config.integer(root + "kit-bans.maximum-bans-per-team"),
                config.bool(root + "default-allow-late-joining"));
    }

    public int requireNexusHealth(int value) {
        if (value < minimumNexusHealth || value > maximumNexusHealth) {
            throw new IllegalArgumentException(
                    "Nexus health must be from " + minimumNexusHealth
                            + " to " + maximumNexusHealth);
        }
        return value;
    }

    public int requireBansPerTeam(int value) {
        if (value < 1 || value > maximumBansPerTeam) {
            throw new IllegalArgumentException(
                    "Bans per team must be from 1 to "
                            + maximumBansPerTeam);
        }
        return value;
    }

    private static Duration seconds(
            ConfigurationDocument document,
            String path
    ) {
        double seconds = document.decimal(path);
        if (!Double.isFinite(seconds) || seconds < 0.0D) {
            throw new IllegalArgumentException(
                    path + " must be a finite non-negative number");
        }
        return Duration.ofNanos(Math.round(seconds * 1_000_000_000.0D));
    }

    private static Duration requirePositive(
            Duration value,
            String name
    ) {
        Duration checked = Objects.requireNonNull(value, name);
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return checked;
    }

    private static Duration requireNonNegative(
            Duration value,
            String name
    ) {
        Duration checked = Objects.requireNonNull(value, name);
        if (checked.isNegative()) {
            throw new IllegalArgumentException(name + " cannot be negative");
        }
        return checked;
    }
}
