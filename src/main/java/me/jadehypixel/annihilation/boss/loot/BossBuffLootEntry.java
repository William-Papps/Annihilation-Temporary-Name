package me.jadehypixel.annihilation.boss.loot;

import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Future-ready team reward definition; providers may replace exact templates. */
public record BossBuffLootEntry(
        String id,
        Optional<ItemStack> template,
        Optional<String> rewardProviderId,
        int weight,
        boolean enabled,
        Optional<String> abilityHandlerId,
        Optional<Duration> duration,
        Map<String, String> teamMetadata
) {
    public BossBuffLootEntry {
        id = Objects.requireNonNull(id, "id").trim();
        if (!id.matches("[a-z0-9_-]+")) {
            throw new IllegalArgumentException("Invalid Boss Buff entry ID");
        }
        template = Objects.requireNonNull(template, "template")
                .map(ItemStack::clone);
        rewardProviderId = Objects.requireNonNull(
                rewardProviderId, "rewardProviderId");
        if (template.isEmpty() == rewardProviderId.isEmpty()) {
            throw new IllegalArgumentException(
                    "A Boss Buff entry needs exactly one template or provider");
        }
        if (weight <= 0) {
            throw new IllegalArgumentException("Boss Buff weight must be positive");
        }
        abilityHandlerId = Objects.requireNonNull(abilityHandlerId, "abilityHandlerId");
        duration = Objects.requireNonNull(duration, "duration");
        duration.ifPresent(value -> {
            if (value.isNegative() || value.isZero()) {
                throw new IllegalArgumentException(
                        "Boss Buff duration must be positive");
            }
        });
        teamMetadata = Map.copyOf(teamMetadata);
    }

    @Override
    public Optional<ItemStack> template() {
        return template.map(ItemStack::clone);
    }
}
