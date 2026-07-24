package me.jadehypixel.annihilation.classes.unlock;

public record XpPurchase(int cost) implements UnlockRequirement {
    public XpPurchase {
        if (cost <= 0) {
            throw new IllegalArgumentException("cost must be positive");
        }
    }

    @Override
    public boolean isSatisfied(int rankPoints, boolean purchased) {
        requireNonNegative(rankPoints);
        return purchased;
    }

    @Override
    public String description() {
        return cost + " XP";
    }

    private static void requireNonNegative(int rankPoints) {
        if (rankPoints < 0) {
            throw new IllegalArgumentException("rankPoints cannot be negative");
        }
    }
}
