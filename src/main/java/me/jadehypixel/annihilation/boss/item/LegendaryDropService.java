package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.boss.BossType;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.random.RandomGenerator;

/** Equal-weight boss-specific Legendary selection from the fixed active pools. */
public final class LegendaryDropService {
    private final SpecialItemRegistry registry;
    private final SpecialItemFactory factory;

    public LegendaryDropService(
            SpecialItemRegistry registry,
            SpecialItemFactory factory
    ) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.factory = Objects.requireNonNull(factory, "factory");
    }

    public Optional<ItemStack> roll(BossType type, RandomGenerator random) {
        List<SpecialItemId> pool = registry.pool(Objects.requireNonNull(type, "type"));
        if (pool.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(factory.create(
                pool.get(Objects.requireNonNull(random, "random").nextInt(pool.size()))));
    }
}
