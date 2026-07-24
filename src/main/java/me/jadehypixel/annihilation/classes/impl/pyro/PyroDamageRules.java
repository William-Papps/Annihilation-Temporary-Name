package me.jadehypixel.annihilation.classes.impl.pyro;

import org.bukkit.event.entity.EntityDamageEvent;

import java.util.Set;

final class PyroDamageRules {
    private static final Set<String> FIRE_PROJECTILE_TYPES = Set.of(
            "minecraft:fireball",
            "minecraft:unattributed_fireball");

    private PyroDamageRules() {
    }

    static boolean isDirectMelee(EntityDamageEvent.DamageCause cause) {
        return cause == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || cause == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK;
    }

    static boolean isFireDamage(
            EntityDamageEvent.DamageCause cause,
            String damageTypeKey
    ) {
        return switch (cause) {
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR, CAMPFIRE -> true;
            default -> FIRE_PROJECTILE_TYPES.contains(damageTypeKey);
        };
    }
}
