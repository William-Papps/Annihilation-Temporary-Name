package me.jadehypixel.annihilation.classes.impl.spy;

import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpyRulesTest {
    private WorldMock world;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void recognizesDirectMeleeAndRearCone() {
        Location target = new Location(world, 0.0D, 64.0D, 0.0D, 0.0F, 70.0F);

        assertTrue(SpyRules.isDirectMelee(EntityDamageEvent.DamageCause.ENTITY_ATTACK));
        assertTrue(SpyRules.isDirectMelee(EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK));
        assertFalse(SpyRules.isDirectMelee(EntityDamageEvent.DamageCause.PROJECTILE));
        assertTrue(SpyRules.isBehind(
                new Location(world, 0.0D, 64.0D, -3.0D), target, 60.0D));
        assertFalse(SpyRules.isBehind(
                new Location(world, 0.0D, 64.0D, 3.0D), target, 60.0D));
        assertThrows(IllegalArgumentException.class,
                () -> SpyRules.isBehind(target, target, 181.0D));
    }

    @Test
    void enemyNexusRestrictionExcludesOwnNexusAndUsesExactRadius() {
        Location red = new Location(world, 0.0D, 64.0D, 0.0D);
        Location blue = new Location(world, 100.0D, 64.0D, 0.0D);
        List<NexusSnapshot> nexuses = List.of(
                new NexusSnapshot(TeamId.RED, red, red, 75, 75),
                new NexusSnapshot(TeamId.BLUE, blue, blue, 75, 75));

        assertFalse(SpyRules.isNearEnemyNexus(red, TeamId.RED, nexuses, 20.0D));
        assertTrue(SpyRules.isNearEnemyNexus(
                new Location(world, 80.0D, 64.0D, 0.0D), TeamId.RED, nexuses, 20.0D));
        assertFalse(SpyRules.isNearEnemyNexus(
                new Location(world, 79.9D, 64.0D, 0.0D), TeamId.RED, nexuses, 20.0D));
    }
}
