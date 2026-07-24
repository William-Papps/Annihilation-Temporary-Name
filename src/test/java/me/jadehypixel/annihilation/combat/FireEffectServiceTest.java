package me.jadehypixel.annihilation.combat;

import me.jadehypixel.annihilation.classes.cooldown.MonotonicClock;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FireEffectServiceTest {
    private ServerMock server;
    private PlayerMock source;
    private PlayerMock target;
    private MutableClock clock;
    private FireEffectService fires;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        WorldMock world = server.addSimpleWorld("world");
        source = server.addPlayer("FireOwner");
        target = server.addPlayer("FireTarget");
        source.teleport(new Location(world, 0.0D, 64.0D, 0.0D));
        target.teleport(new Location(world, 1.0D, 64.0D, 0.0D));
        clock = new MutableClock();
        fires = new FireEffectService(clock);
        server.getPluginManager().registerEvents(
                fires, MockBukkit.createMockPlugin("FireTestPlugin"));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void ignitePreservesLongerFireAndTracksThenExpiresItsOwner() {
        target.setFireTicks(100);
        assertTrue(fires.ignite(source, target, Duration.ofSeconds(3)));

        assertEquals(100, target.getFireTicks());
        assertEquals(source.getUniqueId(), fires.ownerOf(target.getUniqueId()).orElseThrow());

        clock.advance(Duration.ofSeconds(3));
        assertTrue(fires.ownerOf(target.getUniqueId()).isEmpty());
    }

    @Test
    void fireTickCreditsOwnerAndExplicitExtinguishClearsState() {
        fires.ignite(source, target, Duration.ofSeconds(3));
        EntityDamageEvent fireTick = new EntityDamageEvent(
                target,
                EntityDamageEvent.DamageCause.FIRE_TICK,
                DamageSource.builder(DamageType.ON_FIRE).build(),
                1.0D);
        server.getPluginManager().callEvent(fireTick);

        assertEquals(source, target.getKiller());
        fires.extinguish(target);
        assertEquals(0, target.getFireTicks());
        assertEquals(0, fires.activeOwnershipCount());
    }

    @Test
    void rejectsNonPositiveDurations() {
        assertThrows(
                IllegalArgumentException.class,
                () -> fires.ignite(source, target, Duration.ZERO));
    }

    private static final class MutableClock implements MonotonicClock {
        private long now;

        @Override
        public long nanoTime() {
            return now;
        }

        private void advance(Duration duration) {
            now += duration.toNanos();
        }
    }
}
