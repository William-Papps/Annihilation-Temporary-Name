package me.jadehypixel.annihilation.classes.unlock;

/**
 * Official unlock path. A purchase flag represents prior ownership, not current XP balance.
 */
public sealed interface UnlockRequirement permits DefaultUnlock, RankUnlock, XpPurchase, RankOrPurchase {
    boolean isSatisfied(int rankPoints, boolean purchased);

    String description();
}
