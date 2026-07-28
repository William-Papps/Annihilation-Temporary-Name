package me.jadehypixel.annihilation.classes.item;

import java.util.Objects;
import java.util.Set;

public record ClassItemPolicy(
        boolean soulbound,
        boolean movable,
        boolean restoreOnRespawn,
        Set<ItemHand> usableHands,
        boolean abilityStatusVisible
) {
    public ClassItemPolicy(
            boolean soulbound,
            boolean movable,
            boolean restoreOnRespawn,
            Set<ItemHand> usableHands
    ) {
        this(soulbound, movable, restoreOnRespawn, usableHands, false);
    }

    public ClassItemPolicy {
        usableHands = Set.copyOf(Objects.requireNonNull(usableHands, "usableHands"));
    }

    public static ClassItemPolicy standardSoulbound() {
        return new ClassItemPolicy(true, true, true, Set.of(ItemHand.MAIN_HAND), true);
    }

    public static ClassItemPolicy abilitySoulbound(Set<ItemHand> usableHands) {
        return new ClassItemPolicy(true, true, true, usableHands, true);
    }

    public static ClassItemPolicy utilitySoulbound() {
        return new ClassItemPolicy(true, true, true, Set.of(ItemHand.MAIN_HAND), false);
    }

    public static ClassItemPolicy passiveSoulbound() {
        return new ClassItemPolicy(true, true, true, Set.of(), false);
    }
}
