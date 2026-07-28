package me.jadehypixel.annihilation.boss;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.random.RandomGenerator;

/** Weighted selection with an explicit no-consecutive policy. */
public final class BossSelector {
    public Optional<BossType> select(
            List<BossDefinition> candidates,
            BossType previous,
            boolean preventConsecutive,
            RandomGenerator random
    ) {
        List<BossDefinition> enabled = new ArrayList<>(Objects.requireNonNull(
                candidates, "candidates").stream().filter(BossDefinition::enabled).toList());
        if (preventConsecutive && enabled.size() > 1 && previous != null) {
            enabled.removeIf(definition -> definition.type() == previous);
        }
        if (enabled.isEmpty()) {
            return Optional.empty();
        }
        int total = enabled.stream().mapToInt(BossDefinition::selectionWeight).sum();
        int roll = Objects.requireNonNull(random, "random").nextInt(total);
        for (BossDefinition definition : enabled) {
            roll -= definition.selectionWeight();
            if (roll < 0) {
                return Optional.of(definition.type());
            }
        }
        throw new IllegalStateException("Weighted boss selection exhausted");
    }
}
