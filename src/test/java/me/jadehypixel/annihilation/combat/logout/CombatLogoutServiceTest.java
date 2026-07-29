package me.jadehypixel.annihilation.combat.logout;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.rejoin.RejoinOutcome;
import me.jadehypixel.annihilation.map.GameMapDefinition;
import me.jadehypixel.annihilation.map.MapBlockPosition;
import me.jadehypixel.annihilation.map.MapPoint;
import me.jadehypixel.annihilation.map.MapRegion;
import me.jadehypixel.annihilation.map.TeamMapDefinition;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;

import java.time.Duration;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombatLogoutServiceTest {
    private ServerMock server;
    private PluginMock plugin;
    private World world;
    private GameInstanceManager games;
    private GameInstance game;
    private Player logger;
    private Player enemy;
    private Player ally;
    private AtomicInteger kills;
    private CombatLogoutService service;
    private MutableClock clock;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("arena");
        games = new GameInstanceManager();
        game = games.register(GameInstance.builder(GameCategory.PUBLIC)
                .displayId("public-test")
                .mapTemplateId("test")
                .worldId(world.getName())
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .lifecycle(GameLifecycleState.RUNNING)
                .build());
        logger = server.addPlayer("Logger");
        enemy = server.addPlayer("Enemy");
        ally = server.addPlayer("Ally");
        logger.teleport(new Location(world, 0.5D, 65.0D, 0.5D));
        enemy.teleport(new Location(world, 2.5D, 65.0D, 0.5D));
        ally.teleport(new Location(world, 3.5D, 65.0D, 0.5D));
        games.assignParticipant(
                game.id(), logger.getUniqueId(), TeamId.RED);
        games.assignParticipant(
                game.id(), enemy.getUniqueId(), TeamId.BLUE);
        games.assignParticipant(
                game.id(), ally.getUniqueId(), TeamId.RED);
        kills = new AtomicInteger();
        clock = new MutableClock();
        GameMapDefinition map = map();
        service = new CombatLogoutService(
                plugin,
                games,
                new CombatLogoutSettings(
                        true, Duration.ofSeconds(20), true, 30.0D),
                ignored -> map,
                event -> event instanceof EntityDamageByEntityEvent byEntity
                        && byEntity.getDamager() instanceof Player player
                        ? java.util.Optional.of(player.getUniqueId())
                        : java.util.Optional.empty(),
                item -> true,
                (kill, location) -> kills.incrementAndGet(),
                clock);
    }

    @AfterEach
    void tearDown() {
        service.close();
        games.close();
        MockBukkit.unmock();
    }

    @Test
    @SuppressWarnings({"deprecation", "removal"})
    void taggedLeaveSpawnsOneBodyAndEnemyKillDropsOnce() {
        logger.getInventory().setItem(
                0, new ItemStack(Material.DIAMOND, 3));

        assertTrue(service.reserve(
                logger,
                game,
                TeamId.RED,
                OfficialClassIds.CIVILIAN,
                true));
        assertTrue(service.reserve(
                logger,
                game,
                TeamId.RED,
                OfficialClassIds.CIVILIAN,
                true));
        List<Zombie> bodies = world.getEntitiesByClass(
                Zombie.class).stream().toList();
        assertEquals(1, bodies.size());
        assertEquals(
                RejoinOutcome.LOGGER_ACTIVE,
                game.rejoins().find(logger.getUniqueId())
                        .orElseThrow().outcome());

        EntityDamageByEntityEvent lethal = new EntityDamageByEntityEvent(
                enemy,
                bodies.getFirst(),
                EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageSource.builder(DamageType.PLAYER_ATTACK)
                        .withCausingEntity(enemy)
                        .withDirectEntity(enemy)
                        .build(),
                40.0D);
        service.onBodyDamage(lethal);
        service.onBodyDamage(lethal);

        assertTrue(lethal.isCancelled());
        assertFalse(bodies.getFirst().isValid());
        assertEquals(1, kills.get());
        assertEquals(
                RejoinOutcome.RESPAWN_WITH_KIT,
                game.rejoins().find(logger.getUniqueId())
                        .orElseThrow().outcome());
        assertEquals(1, world.getEntitiesByClass(
                org.bukkit.entity.Item.class).size());
    }

    @Test
    void untaggedEnemyNexusLeaveLosesGearWithoutABody() {
        logger.teleport(new Location(
                world, 100.5D, 65.0D, 100.5D));
        logger.getInventory().setItem(
                0, new ItemStack(Material.DIAMOND_SWORD));

        assertTrue(service.reserve(
                logger,
                game,
                TeamId.RED,
                OfficialClassIds.CIVILIAN,
                false));

        assertTrue(world.getEntitiesByClass(Zombie.class).isEmpty());
        var rejoin = game.rejoins().find(
                logger.getUniqueId()).orElseThrow();
        assertEquals(RejoinOutcome.RESPAWN_WITH_KIT, rejoin.outcome());
        assertTrue(rejoin.enemyNexusRestricted());
        assertTrue(java.util.Arrays.stream(
                        rejoin.playerState().storageContents())
                .allMatch(java.util.Objects::isNull));
    }

    @Test
    @SuppressWarnings({"deprecation", "removal"})
    void bodyRejectsFriendlyAndEnvironmentalDamage() {
        assertTrue(service.reserve(
                logger,
                game,
                TeamId.RED,
                OfficialClassIds.CIVILIAN,
                true));
        Zombie body = world.getEntitiesByClass(
                Zombie.class).iterator().next();
        EntityDamageByEntityEvent friendly =
                new EntityDamageByEntityEvent(
                        ally,
                        body,
                        EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                        DamageSource.builder(DamageType.PLAYER_ATTACK)
                                .withCausingEntity(ally)
                                .withDirectEntity(ally)
                                .build(),
                        4.0D);
        EntityDamageEvent fall = new EntityDamageEvent(
                body,
                EntityDamageEvent.DamageCause.FALL,
                DamageSource.builder(DamageType.FALL).build(),
                4.0D);

        service.onBodyDamage(friendly);
        service.onBodyDamage(fall);

        assertTrue(friendly.isCancelled());
        assertTrue(fall.isCancelled());
        assertEquals(20.0D, body.getHealth());
    }

    @Test
    @SuppressWarnings({"deprecation", "removal"})
    void lethalHitCannotDropAfterReservationWasRemoved() {
        logger.getInventory().setItem(
                0, new ItemStack(Material.DIAMOND, 3));
        assertTrue(service.reserve(
                logger,
                game,
                TeamId.RED,
                OfficialClassIds.CIVILIAN,
                true));
        Zombie body = world.getEntitiesByClass(
                Zombie.class).iterator().next();
        assertTrue(game.rejoins().remove(logger.getUniqueId()));
        EntityDamageByEntityEvent lethal =
                new EntityDamageByEntityEvent(
                        enemy,
                        body,
                        EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                        DamageSource.builder(DamageType.PLAYER_ATTACK)
                                .withCausingEntity(enemy)
                                .withDirectEntity(enemy)
                                .build(),
                        40.0D);

        service.onBodyDamage(lethal);

        assertTrue(lethal.isCancelled());
        assertFalse(body.isValid());
        assertEquals(0, kills.get());
        assertTrue(world.getEntitiesByClass(
                org.bukkit.entity.Item.class).isEmpty());
        assertFalse(service.hasUnresolved(logger.getUniqueId()));
    }

    @Test
    void restrictedBodyExpiryDeletesGearWithoutDrops() {
        service.replaceSettings(new CombatLogoutSettings(
                true, Duration.ofNanos(1), true, 30.0D));
        logger.teleport(new Location(
                world, 100.5D, 65.0D, 100.5D));
        logger.getInventory().setItem(
                0, new ItemStack(Material.DIAMOND, 4));
        assertTrue(service.reserve(
                logger,
                game,
                TeamId.RED,
                OfficialClassIds.CIVILIAN,
                true));

        clock.advance(Duration.ofNanos(2));
        service.tick();

        assertTrue(world.getEntitiesByClass(Zombie.class).isEmpty());
        assertTrue(world.getEntitiesByClass(
                org.bukkit.entity.Item.class).isEmpty());
        var rejoin = game.rejoins().find(
                logger.getUniqueId()).orElseThrow();
        assertEquals(RejoinOutcome.RESPAWN_WITH_KIT, rejoin.outcome());
        assertTrue(java.util.Arrays.stream(
                        rejoin.playerState().storageContents())
                .allMatch(java.util.Objects::isNull));
    }

    @Test
    void safeBodyExpiryRetainsItsLastLocationAndHealth() {
        service.replaceSettings(new CombatLogoutSettings(
                true, Duration.ofNanos(1), true, 30.0D));
        logger.setHealth(11.0D);
        assertTrue(service.reserve(
                logger,
                game,
                TeamId.RED,
                OfficialClassIds.CIVILIAN,
                true));
        Zombie body = world.getEntitiesByClass(
                Zombie.class).iterator().next();
        body.teleport(new Location(
                world, 7.5D, 66.0D, 8.5D));
        body.setHealth(6.0D);

        clock.advance(Duration.ofNanos(2));
        service.tick();

        var rejoin = game.rejoins().find(
                logger.getUniqueId()).orElseThrow();
        assertEquals(RejoinOutcome.RESTORE_SNAPSHOT, rejoin.outcome());
        assertEquals(6.0D, rejoin.playerState().health());
        assertEquals(7.5D, rejoin.playerState().location().x());
        assertTrue(world.getEntitiesByClass(Zombie.class).isEmpty());
    }

    private GameMapDefinition map() {
        TeamMapDefinition red = new TeamMapDefinition(
                TeamId.RED,
                new MapPoint(-100.5D, 65.0D, -100.5D),
                new MapBlockPosition(-100, 64, -100),
                List.of(MapRegion.verticalColumn(
                        -110, -90, -110, -90)));
        TeamMapDefinition blue = new TeamMapDefinition(
                TeamId.BLUE,
                new MapPoint(100.5D, 65.0D, 100.5D),
                new MapBlockPosition(100, 64, 100),
                List.of(MapRegion.verticalColumn(
                        90, 110, 90, 110)));
        return new GameMapDefinition(
                "test",
                "Test",
                world.getName(),
                new MapPoint(0.5D, 65.0D, 0.5D),
                List.of(MapRegion.verticalColumn(
                        -200, 200, -200, 200)),
                255,
                List.of(red, blue),
                List.of());
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse(
                "2026-07-30T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
