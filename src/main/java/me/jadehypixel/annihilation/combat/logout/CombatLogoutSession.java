package me.jadehypixel.annihilation.combat.logout;

import me.jadehypixel.annihilation.game.rejoin.GameRejoinSession;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Mutable resolution metadata; the immutable rejoin record owns player state. */
final class CombatLogoutSession {
    private final UUID id;
    private final String playerName;
    private final GameRejoinSession rejoin;
    private final UUID bodyId;
    private final Instant createdAt;
    private final Instant expiresAt;
    private CombatLogoutState state = CombatLogoutState.ACTIVE;

    CombatLogoutSession(
            UUID id,
            String playerName,
            GameRejoinSession rejoin,
            UUID bodyId,
            Instant createdAt,
            Instant expiresAt
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.playerName = Objects.requireNonNull(
                playerName, "playerName");
        this.rejoin = Objects.requireNonNull(rejoin, "rejoin");
        this.bodyId = Objects.requireNonNull(bodyId, "bodyId");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
    }

    synchronized boolean beginReclaim() {
        if (state != CombatLogoutState.ACTIVE) {
            return false;
        }
        state = CombatLogoutState.RECLAIMING;
        return true;
    }

    synchronized boolean cancelReclaim() {
        if (state != CombatLogoutState.RECLAIMING) {
            return false;
        }
        state = CombatLogoutState.ACTIVE;
        return true;
    }

    synchronized boolean claimKill() {
        if (state != CombatLogoutState.ACTIVE) {
            return false;
        }
        state = CombatLogoutState.KILLED;
        return true;
    }

    synchronized boolean claimExpiry() {
        if (state != CombatLogoutState.ACTIVE) {
            return false;
        }
        state = CombatLogoutState.EXPIRED_SAFE;
        return true;
    }

    synchronized boolean resolve() {
        if (state == CombatLogoutState.RESOLVED) {
            return false;
        }
        state = CombatLogoutState.RESOLVED;
        return true;
    }

    synchronized CombatLogoutState state() {
        return state;
    }

    UUID id() {
        return id;
    }

    String playerName() {
        return playerName;
    }

    GameRejoinSession rejoin() {
        return rejoin;
    }

    UUID playerId() {
        return rejoin.playerId();
    }

    UUID gameId() {
        return rejoin.gameId();
    }

    UUID bodyId() {
        return bodyId;
    }

    Instant createdAt() {
        return createdAt;
    }

    Instant expiresAt() {
        return expiresAt;
    }

    boolean restricted() {
        return rejoin.enemyNexusRestricted();
    }
}
