package me.jadehypixel.annihilation.classes.impl.acrobat;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AcrobatBukkitTest {
    private ServerMock server;
    private PlayerMock player;
    private AcrobatClass acrobat;
    private ClassFramework framework;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        WorldMock world = server.addSimpleWorld("world");
        player = server.addPlayer("AcrobatTester");
        player.teleport(new Location(world, 0.0D, 65.0D, 0.0D, -90.0F, 0.0F));
        player.setAllowFlight(false);

        acrobat = new AcrobatClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(acrobat);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        0,
                        Set.of(OfficialClassIds.ACROBAT),
                        Set.of(),
                        false),
                NexusTargetProvider.empty(),
                ignored -> {
                });
        framework.players().select(player.getUniqueId(), OfficialClassIds.ACROBAT);
        framework.players().activateSelected(player.getUniqueId());
        framework.loadouts().apply(player, acrobat.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesBowArrowsAndManagedFlightPermission() {
        assertEquals(Material.BOW, player.getInventory().getItem(4).getType());
        ItemStack arrows = player.getInventory().getItem(5);
        assertEquals(Material.ARROW, arrows.getType());
        assertEquals(6, arrows.getAmount());
        assertTrue(player.getAllowFlight());
        assertFalse(player.isFlying());
    }

    @Test
    void doubleJumpCancelsFlightLaunchesTowardLookAndStartsCooldown() {
        PlayerToggleFlightEvent first = new PlayerToggleFlightEvent(player, true);
        server.getPluginManager().callEvent(first);

        assertTrue(first.isCancelled());
        assertEquals(new Vector(1.0D, 1.0D, 0.0D), player.getVelocity());
        assertFalse(player.getAllowFlight());
        assertFalse(player.isFlying());
        assertEquals(1, framework.cooldowns().activeCount());

        player.setVelocity(new Vector());
        PlayerToggleFlightEvent coolingDown = new PlayerToggleFlightEvent(player, true);
        server.getPluginManager().callEvent(coolingDown);

        assertTrue(coolingDown.isCancelled());
        assertEquals(new Vector(), player.getVelocity());
        assertEquals(1, framework.cooldowns().activeCount());

        server.getScheduler().performTicks(160L);
        assertTrue(player.getAllowFlight());
        PlayerToggleFlightEvent recharged = new PlayerToggleFlightEvent(player, true);
        server.getPluginManager().callEvent(recharged);
        assertTrue(recharged.isCancelled());
        assertEquals(new Vector(1.0D, 1.0D, 0.0D), player.getVelocity());
    }

    @Test
    void cancelsAllFallDamageAndClampsHungerToSeven() {
        EntityDamageEvent fall = new EntityDamageEvent(
                player,
                EntityDamageEvent.DamageCause.FALL,
                DamageSource.builder(DamageType.FALL).build(),
                20.0D);
        server.getPluginManager().callEvent(fall);
        assertTrue(fall.isCancelled());

        FoodLevelChangeEvent hunger = new FoodLevelChangeEvent(player, 3, null);
        server.getPluginManager().callEvent(hunger);
        assertEquals(7, hunger.getFoodLevel());
    }

    @Test
    void classChangeRestoresPreviousFlightPermissionAndStopsInterception() {
        framework.players().select(player.getUniqueId(), OfficialClassIds.CIVILIAN);
        framework.players().activateSelected(player.getUniqueId());

        assertFalse(player.getAllowFlight());
        PlayerToggleFlightEvent event = new PlayerToggleFlightEvent(player, true);
        server.getPluginManager().callEvent(event);
        assertFalse(event.isCancelled());
    }

    @Test
    void creativeFlightIsNotIntercepted() {
        player.setGameMode(GameMode.CREATIVE);
        PlayerToggleFlightEvent event = new PlayerToggleFlightEvent(player, true);
        server.getPluginManager().callEvent(event);

        assertFalse(event.isCancelled());
    }
}
