package me.jadehypixel.annihilation.classes.impl.healer;

import org.bukkit.potion.PotionEffectType;

import java.util.Comparator;
import java.util.List;

final class HealerRules {
    private static final Comparator<HealerTargetCandidate> TARGET_ORDER =
            Comparator.comparingDouble(HealerTargetCandidate::health)
                    .thenComparingDouble(HealerTargetCandidate::distanceSquared)
                    .thenComparing(candidate -> candidate.playerId().toString());

    private HealerRules() {
    }

    static List<HealerTargetCandidate> selectLowestHealth(
            List<HealerTargetCandidate> candidates,
            int maximumTargets
    ) {
        if (maximumTargets <= 0) {
            throw new IllegalArgumentException("maximumTargets must be positive");
        }
        return candidates.stream()
                .sorted(TARGET_ORDER)
                .limit(maximumTargets)
                .toList();
    }

    static boolean isNegative(PotionEffectType type) {
        return type != null && type.getEffectCategory() == PotionEffectType.Category.HARMFUL;
    }
}
