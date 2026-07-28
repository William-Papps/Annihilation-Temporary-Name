package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.cooldown.CooldownService;

import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

/** Item cooldown adapter keyed only by player, stable item and ability. */
public final class SpecialItemCooldownService {
    private static final ClassId NAMESPACE = ClassId.of("boss_items");
    private final CooldownService cooldowns;

    public SpecialItemCooldownService(CooldownService cooldowns) {
        this.cooldowns = Objects.requireNonNull(cooldowns, "cooldowns");
    }

    public boolean tryStart(
            UUID player,
            SpecialItemId item,
            String ability,
            Duration duration
    ) {
        return cooldowns.tryStart(key(player, item, ability), duration);
    }

    public Duration remaining(UUID player, SpecialItemId item, String ability) {
        return cooldowns.remaining(key(player, item, ability));
    }

    public boolean ready(UUID player, SpecialItemId item, String ability) {
        return cooldowns.isReady(key(player, item, ability));
    }

    public void clearMatch() {
        cooldowns.clear(NAMESPACE);
    }

    private static CooldownKey key(
            UUID player,
            SpecialItemId item,
            String ability
    ) {
        return new CooldownKey(NAMESPACE, item.id() + "_" + ability,
                CooldownScope.PLAYER, player.toString());
    }
}
