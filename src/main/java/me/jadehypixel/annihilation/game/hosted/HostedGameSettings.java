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
        Duration abandonmentGrace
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
        return new HostedGameSettings(
                config.bool(root + "enabled"),
                config.integer(root + "maximum-active-global"),
                config.integer(root + "maximum-per-player"),
                seconds(config, root + "creation-cooldown-seconds"),
                seconds(config, root + "draft-expiry-seconds"),
                visibility,
                seconds(config, root + "host-reconnect-grace-seconds"),
                seconds(config, root + "abandonment-grace-seconds"));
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
