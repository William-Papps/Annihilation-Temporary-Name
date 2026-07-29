package me.jadehypixel.annihilation.lobby.hostedui;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/** Coalesced update delivered to one open Hosted GUI. */
public record HostedGuiRefresh(
        Set<HostedGameStateChangeType> changes,
        long revision,
        boolean fullRefresh
) {
    public HostedGuiRefresh {
        changes = Set.copyOf(Objects.requireNonNull(changes, "changes"));
        if (revision < 0L) {
            throw new IllegalArgumentException(
                    "revision cannot be negative");
        }
    }

    public static HostedGuiRefresh full(long revision) {
        return new HostedGuiRefresh(
                EnumSet.of(HostedGameStateChangeType.FULL_REFRESH),
                revision,
                true);
    }
}
