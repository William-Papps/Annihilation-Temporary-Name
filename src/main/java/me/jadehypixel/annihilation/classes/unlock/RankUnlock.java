package me.jadehypixel.annihilation.classes.unlock;

public record RankUnlock(int requiredPoints) implements UnlockRequirement {
    public RankUnlock {
        if (requiredPoints <= 0) {
            throw new IllegalArgumentException("requiredPoints must be positive");
        }
    }

    @Override
    public boolean isSatisfied(int rankPoints, boolean purchased) {
        requireNonNegative(rankPoints);
        return rankPoints >= requiredPoints;
    }

    @Override
    public String description() {
        return requiredPoints + " rank points";
    }

    private static void requireNonNegative(int rankPoints) {
        if (rankPoints < 0) {
            throw new IllegalArgumentException("rankPoints cannot be negative");
        }
    }
}
