package me.jadehypixel.annihilation.classes.impl.pyro;

import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PyroDamageRulesTest {
    @Test
    void recognizesDirectAndSweepMeleeOnly() {
        assertTrue(PyroDamageRules.isDirectMelee(
                EntityDamageEvent.DamageCause.ENTITY_ATTACK));
        assertTrue(PyroDamageRules.isDirectMelee(
                EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK));
        assertFalse(PyroDamageRules.isDirectMelee(
                EntityDamageEvent.DamageCause.PROJECTILE));
        assertFalse(PyroDamageRules.isDirectMelee(
                EntityDamageEvent.DamageCause.FIRE_TICK));
    }

    @Test
    void recognizesEnvironmentalAndProjectileFireWithoutPhysicalWeaponDamage() {
        assertTrue(PyroDamageRules.isFireDamage(
                EntityDamageEvent.DamageCause.FIRE, "minecraft:in_fire"));
        assertTrue(PyroDamageRules.isFireDamage(
                EntityDamageEvent.DamageCause.LAVA, "minecraft:lava"));
        assertTrue(PyroDamageRules.isFireDamage(
                EntityDamageEvent.DamageCause.HOT_FLOOR, "minecraft:hot_floor"));
        assertTrue(PyroDamageRules.isFireDamage(
                EntityDamageEvent.DamageCause.PROJECTILE, "minecraft:fireball"));
        assertFalse(PyroDamageRules.isFireDamage(
                EntityDamageEvent.DamageCause.ENTITY_ATTACK, "minecraft:player_attack"));
    }
}
