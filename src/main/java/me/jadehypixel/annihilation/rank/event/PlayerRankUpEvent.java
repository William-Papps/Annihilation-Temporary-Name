package me.jadehypixel.annihilation.rank.event;

import me.jadehypixel.annihilation.rank.RankDefinition;
import me.jadehypixel.annihilation.rank.RankXpAwardReason;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Objects;
import java.util.UUID;

public final class PlayerRankUpEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID playerId;
    private final long previousRankXp;
    private final long newRankXp;
    private final RankDefinition previousRank;
    private final RankDefinition newRank;
    private final RankXpAwardReason reason;

    public PlayerRankUpEvent(
            UUID playerId,
            long previousRankXp,
            long newRankXp,
            RankDefinition previousRank,
            RankDefinition newRank,
            RankXpAwardReason reason
    ) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.previousRankXp = previousRankXp;
        this.newRankXp = newRankXp;
        this.previousRank = Objects.requireNonNull(previousRank, "previousRank");
        this.newRank = Objects.requireNonNull(newRank, "newRank");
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

    public RankDefinition previousRank() {
        return previousRank;
    }

    public RankDefinition newRank() {
        return newRank;
    }

    public RankXpAwardReason reason() {
        return reason;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
