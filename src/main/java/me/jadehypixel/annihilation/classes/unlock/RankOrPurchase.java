package me.jadehypixel.annihilation.classes.unlock;

public record RankOrPurchase(int requiredPoints, int cost) implements UnlockRequirement {
    public RankOrPurchase {
        if (requiredPoints <= 0) {
            throw new IllegalArgumentException("requiredPoints must be positive");
        }
        if (cost <= 0) {
            throw new IllegalArgumentException("cost must be positive");
        }
    }

    @Override
    public boolean isSatisfied(int rankPoints, boolean purchased) {
        requireNonNegative(rankPoints);
        return rankPoints >= requiredPoints || purchased;
    }

    @Override
    public String description() {
        return requiredPoints + " rank points or " + cost + " XP";
    }

    private static void requireNonNegative(int rankPoints) {
        if (rankPoints < 0) {
            throw new IllegalArgumentException("rankPoints cannot be negative");
        }
    }
}
