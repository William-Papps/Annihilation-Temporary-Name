package me.jadehypixel.annihilation.classes.impl.transporter;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.Objects;
import java.util.UUID;

final class TransporterPortalPair {
    private final UUID id;
    private final UUID ownerId;
    private final TeamId ownerTeam;
    private TransporterPortalEndpoint first;
    private TransporterPortalEndpoint second;

    TransporterPortalPair(
            UUID id,
            UUID ownerId,
            TeamId ownerTeam,
            TransporterPortalEndpoint first
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.ownerTeam = Objects.requireNonNull(ownerTeam, "ownerTeam");
        this.first = Objects.requireNonNull(first, "first");
    }

    UUID id() {
        return id;
    }

    UUID ownerId() {
        return ownerId;
    }

    TeamId ownerTeam() {
        return ownerTeam;
    }

    TransporterPortalEndpoint first() {
        return first;
    }

    void first(TransporterPortalEndpoint endpoint) {
        first = Objects.requireNonNull(endpoint, "endpoint");
    }

    TransporterPortalEndpoint second() {
        return second;
    }

    void second(TransporterPortalEndpoint endpoint) {
        second = endpoint;
    }

    boolean complete() {
        return second != null;
    }

    TransporterPortalEndpoint other(TransporterPortalEndpoint endpoint) {
        if (endpoint == first) {
            return second;
        }
        if (endpoint == second) {
            return first;
        }
        return null;
    }
}
