package me.jadehypixel.annihilation.classes.item;

import java.util.Objects;
import java.util.Set;

public record ClassItemPolicy(
        boolean soulbound,
        boolean movable,
        boolean restoreOnRespawn,
        Set<ItemHand> usableHands
) {
    public ClassItemPolicy {
        usableHands = Set.copyOf(Objects.requireNonNull(usableHands, "usableHands"));
    }

    public static ClassItemPolicy standardSoulbound() {
        return new ClassItemPolicy(true, true, true, Set.of(ItemHand.MAIN_HAND));
    }

    public static ClassItemPolicy passiveSoulbound() {
        return new ClassItemPolicy(true, true, true, Set.of());
    }
}
