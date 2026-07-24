package me.jadehypixel.annihilation.classes.unlock;

public record DefaultUnlock() implements UnlockRequirement {
    @Override
    public boolean isSatisfied(int rankPoints, boolean purchased) {
        requireNonNegative(rankPoints);
        return true;
    }

    @Override
    public String description() {
        return "Default";
    }

    private static void requireNonNegative(int rankPoints) {
        if (rankPoints < 0) {
            throw new IllegalArgumentException("rankPoints cannot be negative");
        }
    }
}
