package me.jadehypixel.annihilation.combat;

import com.google.common.base.Function;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Map;
import java.util.EnumMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FinalDamageScalerTest {
    private ServerMock server;
    private PlayerMock attacker;
    private PlayerMock target;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        attacker = server.addPlayer("Attacker");
        target = server.addPlayer("Target");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void multipliesSimpleFinalDamage() {
        EntityDamageByEntityEvent event = simpleDamage(attacker, target, 10.0D);

        FinalDamageScaler.multiply(event, 1.3D);

        assertEquals(13.0D, event.getFinalDamage(), 0.000_001D);
    }

    @Test
    @SuppressWarnings({"deprecation", "removal"})
    void solvesForFinalDamageAfterModifiersRatherThanScalingOnlyRawDamage() {
        Map<EntityDamageEvent.DamageModifier, Double> modifiers =
                new EnumMap<>(EntityDamageEvent.DamageModifier.class);
        modifiers.put(EntityDamageEvent.DamageModifier.BASE, 10.0D);
        modifiers.put(EntityDamageEvent.DamageModifier.ARMOR, -5.0D);
        Map<EntityDamageEvent.DamageModifier, Function<? super Double, Double>> functions =
                new EnumMap<>(EntityDamageEvent.DamageModifier.class);
        functions.put(EntityDamageEvent.DamageModifier.BASE, damage -> 0.0D);
        functions.put(EntityDamageEvent.DamageModifier.ARMOR, damage -> -damage * 0.5D);
        EntityDamageByEntityEvent event = new EntityDamageByEntityEvent(
                attacker,
                target,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageSource.builder(DamageType.PLAYER_ATTACK)
                        .withCausingEntity(attacker)
                        .withDirectEntity(attacker)
                        .build(),
                modifiers,
                functions,
                false);

        FinalDamageScaler.multiply(event, 1.3D);

        assertEquals(6.5D, event.getFinalDamage(), 0.000_001D);
    }

    @Test
    @SuppressWarnings({"deprecation", "removal"})
    void addsAnExactAmountAfterModifiers() {
        Map<EntityDamageEvent.DamageModifier, Double> modifiers =
                new EnumMap<>(EntityDamageEvent.DamageModifier.class);
        modifiers.put(EntityDamageEvent.DamageModifier.BASE, 10.0D);
        modifiers.put(EntityDamageEvent.DamageModifier.ARMOR, -5.0D);
        Map<EntityDamageEvent.DamageModifier, Function<? super Double, Double>> functions =
                new EnumMap<>(EntityDamageEvent.DamageModifier.class);
        functions.put(EntityDamageEvent.DamageModifier.BASE, damage -> 0.0D);
        functions.put(EntityDamageEvent.DamageModifier.ARMOR, damage -> -damage * 0.5D);
        EntityDamageByEntityEvent event = new EntityDamageByEntityEvent(
                attacker,
                target,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageSource.builder(DamageType.PLAYER_ATTACK)
                        .withCausingEntity(attacker)
                        .withDirectEntity(attacker)
                        .build(),
                modifiers,
                functions,
                false);

        FinalDamageScaler.add(event, 1.0D);

        assertEquals(6.0D, event.getFinalDamage(), 0.000_001D);
    }

    @Test
    void addRejectsInvalidValuesAndDoesNothingToZeroFinalDamage() {
        EntityDamageByEntityEvent event = simpleDamage(attacker, target, 0.0D);

        FinalDamageScaler.add(event, 1.0D);

        assertEquals(0.0D, event.getFinalDamage(), 0.0D);
        assertThrows(IllegalArgumentException.class,
                () -> FinalDamageScaler.add(event, -1.0D));
        assertThrows(IllegalArgumentException.class,
                () -> FinalDamageScaler.add(event, Double.NaN));
    }

    @SuppressWarnings("removal")
    private static EntityDamageByEntityEvent simpleDamage(
            Player attacker,
            Player target,
            double damage
    ) {
        return new EntityDamageByEntityEvent(
                attacker,
                target,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageSource.builder(DamageType.PLAYER_ATTACK)
                        .withCausingEntity(attacker)
                        .withDirectEntity(attacker)
                        .build(),
                damage);
    }
}
