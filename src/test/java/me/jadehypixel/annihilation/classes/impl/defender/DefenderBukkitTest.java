package me.jadehypixel.annihilation.classes.impl.defender;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.nexus.NexusRepairResult;
import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefenderBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock owner;
    private PlayerMock ally;
    private PlayerMock enemy;
    private DefenderClass defender;
    private ClassFramework framework;
    private Location nexusLocation;
    private Location warpDestination;
    private final AtomicInteger nexusHealth = new AtomicInteger(75);
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        nexusLocation = new Location(world, 0.0D, 64.0D, 0.0D);
        warpDestination = new Location(world, 2.5D, 64.0D, 0.5D);
        owner = addPlayer("DefenderOwner", 10.0D, TeamId.RED);
        ally = addPlayer("DefenderAlly", 12.0D, TeamId.RED);
        enemy = addPlayer("DefenderEnemy", 14.0D, TeamId.BLUE);
        defender = new DefenderClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(defender);
        registry.freeze();
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000, Set.of(OfficialClassIds.DEFENDER), Set.of(), false),
                NexusTargetProvider.empty(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                nexusService());
        framework.players().select(owner.getUniqueId(), OfficialClassIds.DEFENDER);
        framework.players().activateSelected(owner.getUniqueId());
        framework.loadouts().apply(owner, defender.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesWoodenToolsTwoTaggedItemsAndChainmailChestplate() {
        assertEquals(Material.WOODEN_SWORD, owner.getInventory().getItem(0).getType());
        assertEquals(Material.WOODEN_PICKAXE, owner.getInventory().getItem(1).getType());
        assertEquals(Material.WOODEN_AXE, owner.getInventory().getItem(2).getType());
        assertEquals(Material.WOODEN_SHOVEL, owner.getInventory().getItem(3).getType());
        assertEquals(DefenderClass.GUARDIANS_WARP,
                framework.itemTagger().identify(owner.getInventory().getItem(4)).orElseThrow());
        assertEquals(DefenderClass.ALERT_ITEM,
                framework.itemTagger().identify(owner.getInventory().getItem(5)).orElseThrow());
        assertEquals(Material.CHAINMAIL_CHESTPLATE,
                owner.getInventory().getChestplate().getType());
    }

    @Test
    void passiveUsesWholeHpThresholdsAndTracksNexusRepairs() {
        nexusHealth.set(74);
        defender.synchronizePassive(owner);

        assertTrue(owner.hasPotionEffect(PotionEffectType.REGENERATION));
        assertEquals(1.0D, defender.appliedHealthBonus(owner.getUniqueId()));
        assertEquals(21.0D,
                owner.getAttribute(Attribute.MAX_HEALTH).getValue(), 0.000_001D);

        nexusHealth.set(64);
        defender.synchronizePassive(owner);
        assertEquals(2.0D, defender.appliedHealthBonus(owner.getUniqueId()));
        assertEquals(22.0D,
                owner.getAttribute(Attribute.MAX_HEALTH).getValue(), 0.000_001D);

        owner.setHealth(22.0D);
        nexusHealth.set(75);
        defender.synchronizePassive(owner);
        assertEquals(20.0D,
                owner.getAttribute(Attribute.MAX_HEALTH).getValue(), 0.000_001D);
        assertEquals(20.0D, owner.getHealth(), 0.000_001D);
    }

    @Test
    void leavingRadiusRemovesOnlyDefenderOwnedPassiveEffects() {
        defender.synchronizePassive(owner);
        assertTrue(owner.hasPotionEffect(PotionEffectType.REGENERATION));

        owner.teleport(new Location(world, 51.0D, 64.0D, 0.0D));
        defender.synchronizePassive(owner);
        assertFalse(owner.hasPotionEffect(PotionEffectType.REGENERATION));

        owner.addPotionEffect(new PotionEffect(
                PotionEffectType.REGENERATION, 200, 1));
        owner.teleport(new Location(world, 10.0D, 64.0D, 0.0D));
        defender.synchronizePassive(owner);
        owner.teleport(new Location(world, 51.0D, 64.0D, 0.0D));
        defender.synchronizePassive(owner);

        PotionEffect external = owner.getPotionEffect(PotionEffectType.REGENERATION);
        assertNotNull(external);
        assertEquals(1, external.getAmplifier());
    }

    @Test
    void warpRequiresFriendlyNexusRadiusAndStartsCooldownOnlyOnSuccess() {
        owner.teleport(new Location(world, 51.0D, 64.0D, 0.0D));
        assertFalse(defender.activateWarp(owner));

        owner.teleport(new Location(world, 10.0D, 64.0D, 0.0D));
        assertTrue(defender.activateWarp(owner));
        assertEquals(warpDestination.getX(), owner.getLocation().getX(), 0.000_001D);

        owner.teleport(new Location(world, 10.0D, 64.0D, 0.0D));
        assertFalse(defender.activateWarp(owner));
        assertEquals(10.0D, owner.getLocation().getX(), 0.000_001D);
    }

    @Test
    void taggedWarpRightClickUsesTheSamePath() {
        ItemStack warp = owner.getInventory().getItem(4);
        PlayerInteractEvent event = new PlayerInteractEvent(
                owner, Action.RIGHT_CLICK_AIR, warp, null, null, EquipmentSlot.HAND);

        server.getPluginManager().callEvent(event);

        assertEquals(Event.Result.DENY, event.useItemInHand());
        assertEquals(warpDestination.getX(), owner.getLocation().getX(), 0.000_001D);
    }

    @Test
    void cancelledWarpDoesNotConsumeCooldown() {
        CancellingTeleportListener cancellation = new CancellingTeleportListener();
        server.getPluginManager().registerEvents(cancellation, framework.plugin());

        assertFalse(defender.activateWarp(owner));
        HandlerList.unregisterAll(cancellation);
        assertTrue(defender.activateWarp(owner));
    }

    @Test
    void alertPersistsOwnerDeathAndCannotBeCollectedByAnyone() {
        Item alert = placeAlert();
        assertEquals(1, defender.alertCount());
        assertTrue(owner.getInventory().getItem(5) == null
                || owner.getInventory().getItem(5).getType().isAir());

        framework.players().deactivate(owner.getUniqueId(), UnequipReason.DEATH);
        assertEquals(1, defender.alertCount());

        EntityPickupItemEvent friendlyPickup = new EntityPickupItemEvent(ally, alert, 0);
        server.getPluginManager().callEvent(friendlyPickup);
        assertTrue(friendlyPickup.isCancelled());
        assertEquals(1, defender.alertCount());

        enemy.getInventory().setItemInMainHand(new ItemStack(Material.STONE));
        EntityPickupItemEvent occupiedPickup = new EntityPickupItemEvent(enemy, alert, 0);
        server.getPluginManager().callEvent(occupiedPickup);
        assertTrue(occupiedPickup.isCancelled());
        assertEquals(1, defender.alertCount());

        enemy.getInventory().setItemInMainHand(null);
        EntityPickupItemEvent enemyPickup = new EntityPickupItemEvent(enemy, alert, 0);
        server.getPluginManager().callEvent(enemyPickup);

        assertTrue(enemyPickup.isCancelled());
        assertEquals(1, defender.alertCount());
        assertTrue(enemy.getInventory().getItemInMainHand().isEmpty());
        assertTrue(alert.isValid());
    }

    @Test
    void roundCleanupRemovesUntriggeredAlerts() {
        Item alert = placeAlert();

        framework.endRound();

        assertEquals(0, defender.alertCount());
        assertFalse(alert.isValid());
    }

    @Test
    void placedAlertCancelsDespawn() {
        Item alert = placeAlert();
        ItemDespawnEvent despawn = new ItemDespawnEvent(alert, alert.getLocation());

        server.getPluginManager().callEvent(despawn);

        assertTrue(despawn.isCancelled());
        assertEquals(1, defender.alertCount());
    }

    private Item placeAlert() {
        owner.getInventory().setHeldItemSlot(5);
        ItemStack controller = owner.getInventory().getItem(5);
        PlayerInteractEvent event = new PlayerInteractEvent(
                owner, Action.RIGHT_CLICK_AIR, controller, null, null, EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        assertEquals(Event.Result.DENY, event.useItemInHand());
        return world.getEntitiesByClass(Item.class).stream()
                .findFirst()
                .orElseThrow();
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private NexusHealthService nexusService() {
        return new NexusHealthService() {
            @Override
            public NexusRepairResult repair(Player source, TeamId team, int amount) {
                int previous = nexusHealth.getAndAdd(amount);
                return new NexusRepairResult(previous, previous + amount);
            }

            @Override
            public Optional<NexusSnapshot> snapshot(TeamId team) {
                if (team != TeamId.RED) {
                    return Optional.empty();
                }
                return Optional.of(new NexusSnapshot(
                        TeamId.RED,
                        nexusLocation,
                        warpDestination,
                        nexusHealth.get(),
                        75));
            }
        };
    }

    private static final class CancellingTeleportListener implements Listener {
        @EventHandler
        public void onTeleport(PlayerTeleportEvent event) {
            event.setCancelled(true);
        }
    }
}
