package me.jadehypixel.annihilation.game;

import com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent;
import net.kyori.adventure.key.Key;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldEnvironmentPolicyTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock player;
    private WorldEnvironmentPolicy policy;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("arena");
        player = server.addPlayer();
        player.teleport(new Location(world, 0.0D, 65.0D, 0.0D));
        policy = new WorldEnvironmentPolicy(
                plugin,
                new WorldEnvironmentSettings(
                        false, false, false, false, false),
                world::getSpawnLocation,
                (cause, location) -> location.getBlockX() == 5);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void blocksOrdinaryDimensionPortalsButLeavesAuthoredPortalsForTheirServices() {
        PlayerPortalEvent ordinaryNether = portal(
                new Location(world, 0.0D, 65.0D, 0.0D),
                PlayerTeleportEvent.TeleportCause.NETHER_PORTAL);
        policy.onPortal(ordinaryNether);
        assertTrue(ordinaryNether.isCancelled());
        assertFalse(ordinaryNether.getCanCreatePortal());

        PlayerPortalEvent authoredClass = portal(
                new Location(world, 5.0D, 65.0D, 0.0D),
                PlayerTeleportEvent.TeleportCause.NETHER_PORTAL);
        policy.onPortal(authoredClass);
        assertFalse(authoredClass.isCancelled());

        PlayerPortalEvent ordinaryEnd = portal(
                new Location(world, 0.0D, 65.0D, 0.0D),
                PlayerTeleportEvent.TeleportCause.END_PORTAL);
        policy.onPortal(ordinaryEnd);
        assertTrue(ordinaryEnd.isCancelled());
    }

    @Test
    void blocksDirectTeleportIntoDisabledDimension() {
        World nether = server.createWorld(
                new WorldCreator("world_nether")
                        .environment(World.Environment.NETHER));
        PlayerTeleportEvent event = new PlayerTeleportEvent(
                player,
                player.getLocation(),
                new Location(nether, 0.0D, 64.0D, 0.0D),
                PlayerTeleportEvent.TeleportCause.COMMAND);

        policy.onTeleport(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void blocksAutomaticSpawnsButAllowsExplicitPluginSpawns() {
        LivingEntity entity = world.spawn(
                new Location(world, 0.0D, 64.0D, 0.0D),
                Zombie.class);
        CreatureSpawnEvent natural = new CreatureSpawnEvent(
                entity,
                CreatureSpawnEvent.SpawnReason.NATURAL);
        policy.onCreatureSpawn(natural);
        assertTrue(natural.isCancelled());

        CreatureSpawnEvent custom = new CreatureSpawnEvent(
                entity,
                CreatureSpawnEvent.SpawnReason.CUSTOM);
        policy.onCreatureSpawn(custom);
        assertFalse(custom.isCancelled());
    }

    @Test
    void blocksOnlyVanillaMinecraftAdvancements() {
        Advancement vanillaAdvancement = advancement("minecraft");
        Player advancementPlayer = advancementPlayer(vanillaAdvancement);
        PlayerAdvancementCriterionGrantEvent vanilla =
                new PlayerAdvancementCriterionGrantEvent(
                        advancementPlayer,
                        vanillaAdvancement,
                        "criterion");
        policy.onAdvancementCriterion(vanilla);
        assertTrue(vanilla.isCancelled());

        PlayerAdvancementCriterionGrantEvent pluginAdvancement =
                new PlayerAdvancementCriterionGrantEvent(
                        advancementPlayer,
                        advancement("annihilation"),
                        "criterion");
        policy.onAdvancementCriterion(pluginAdvancement);
        assertFalse(pluginAdvancement.isCancelled());
    }

    @Test
    void blocksSpreadLavaIgnitionAndBlockConsumption() {
        var source = world.getBlockAt(0, 64, 0);
        source.setType(Material.FIRE);
        var target = world.getBlockAt(1, 64, 0);
        BlockSpreadEvent spread =
                new BlockSpreadEvent(target, source, target.getState());
        policy.onFireSpread(spread);
        assertTrue(spread.isCancelled());

        BlockIgniteEvent ignite = new BlockIgniteEvent(
                target,
                BlockIgniteEvent.IgniteCause.LAVA,
                source);
        policy.onFireIgnite(ignite);
        assertTrue(ignite.isCancelled());

        BlockBurnEvent burn = new BlockBurnEvent(target, source);
        policy.onBlockBurn(burn);
        assertTrue(burn.isCancelled());
    }

    @Test
    void worldLoadAppliesGlobalSpawnAndAdvancementRules() {
        policy.onWorldLoad(new WorldLoadEvent(world));

        assertFalse(world.getAllowAnimals());
        assertFalse(world.getAllowMonsters());
        assertFalse(world.getGameRuleValue(GameRules.SPAWN_MOBS));
        assertFalse(world.getGameRuleValue(
                GameRules.SHOW_ADVANCEMENT_MESSAGES));
    }

    private PlayerPortalEvent portal(
            Location from,
            PlayerTeleportEvent.TeleportCause cause
    ) {
        return new PlayerPortalEvent(
                player,
                from,
                null,
                cause);
    }

    private static Advancement advancement(String namespace) {
        return (Advancement) Proxy.newProxyInstance(
                Advancement.class.getClassLoader(),
                new Class<?>[]{Advancement.class},
                (proxy, method, arguments) -> {
                    if (method.getName().equals("key")) {
                        return Key.key(namespace, "test");
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    private static Player advancementPlayer(Advancement advancement) {
        AdvancementProgress progress = (AdvancementProgress) Proxy.newProxyInstance(
                AdvancementProgress.class.getClassLoader(),
                new Class<?>[]{AdvancementProgress.class},
                (proxy, method, arguments) -> {
                    if (method.getName().equals("getAdvancement")) {
                        return advancement;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, arguments) -> {
                    if (method.getName().equals("getAdvancementProgress")) {
                        return progress;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }
}
