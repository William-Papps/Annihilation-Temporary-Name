package me.jadehypixel.annihilation.rank.event;

import me.jadehypixel.annihilation.rank.RankXpAwardReason;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Objects;
import java.util.UUID;

public final class PlayerRankXpChangeEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID playerId;
    private final long previousRankXp;
    private final long newRankXp;
    private final RankXpAwardReason reason;
    private boolean cancelled;

    public PlayerRankXpChangeEvent(
            UUID playerId, long previousRankXp, long newRankXp, RankXpAwardReason reason) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.previousRankXp = previousRankXp;
        this.newRankXp = newRankXp;
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public UUID playerId() {
        return playerId;
    }

    public long previousRankXp() {
        return previousRankXp;
    }

    public long newRankXp() {
        return newRankXp;
    }

    public RankXpAwardReason reason() {
        return reason;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
