package me.jadehypixel.annihilation.combat;

import org.bukkit.damage.DamageType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PaperCombatServiceTest {
    @Test
    void mapsSupportedIntentsToNativePaperDamageTypes() {
        assertEquals(DamageType.PLAYER_ATTACK,
                PaperCombatService.damageType(DamageKind.PHYSICAL));
        assertEquals(DamageType.MOB_PROJECTILE,
                PaperCombatService.damageType(DamageKind.PROJECTILE));
        assertEquals(DamageType.PLAYER_EXPLOSION,
                PaperCombatService.damageType(DamageKind.EXPLOSION));
        assertEquals(DamageType.MAGIC,
                PaperCombatService.damageType(DamageKind.MAGIC));
        assertEquals(DamageType.ON_FIRE,
                PaperCombatService.damageType(DamageKind.FIRE));
        assertEquals(DamageType.DROWN,
                PaperCombatService.damageType(DamageKind.DROWNING));
        assertEquals(DamageType.GENERIC_KILL,
                PaperCombatService.damageType(DamageKind.TRUE));
    }
}
