package me.jadehypixel.annihilation.classes.impl.bloodmage;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BloodmageBukkitTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock caster;
    private PlayerMock ally;
    private PlayerMock enemy;
    private PlayerMock farEnemy;
    private BloodmageClass bloodmage;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        plugin.getConfig().set("classes.bloodmage.poison.chance", 1.0D);
        plugin.getConfig().set("classes.bloodmage.corrupt.cooldown-seconds", 0);
        plugin.getConfig().set("classes.bloodmage.terraform.cooldown-seconds", 0);
        world = server.addSimpleWorld("world");
        createGround();
        caster = addPlayer("BloodmageTester", 0.5D, 65.0D, 0.5D, TeamId.RED);
        ally = addPlayer("BloodmageAlly", 1.5D, 65.0D, 0.5D, TeamId.RED);
        enemy = addPlayer("BloodmageEnemy", 3.5D, 65.0D, 0.5D, TeamId.BLUE);
        farEnemy = addPlayer("BloodmageFarEnemy", 8.5D, 65.0D, 0.5D, TeamId.BLUE);
        bloodmage = new BloodmageClass(location -> location.getBlockX() == 1
                && location.getBlockY() == 64
                && location.getBlockZ() == 0);
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(bloodmage);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        0, Set.of(OfficialClassIds.BLOODMAGE), Set.of(), false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)));
        framework.players().select(caster.getUniqueId(), OfficialClassIds.BLOODMAGE);
        framework.players().activateSelected(caster.getUniqueId());
        framework.loadouts().apply(caster, bloodmage.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTheDocumentedLoadoutWithoutRemovingCommonTools() {
        assertEquals(Material.STONE_SWORD, caster.getInventory().getItem(0).getType());
        assertEquals(Material.WOODEN_PICKAXE, caster.getInventory().getItem(1).getType());
        assertEquals(Material.WOODEN_AXE, caster.getInventory().getItem(2).getType());
        assertEquals(Material.WOODEN_SHOVEL, caster.getInventory().getItem(3).getType());
        assertEquals(Material.FERMENTED_SPIDER_EYE,
                caster.getInventory().getItem(4).getType());
        assertEquals(BloodmageClass.CORRUPT, framework.itemTagger().identify(
                caster.getInventory().getItem(4)).orElseThrow());
        assertEquals(Material.CRIMSON_HYPHAE, caster.getInventory().getItem(5).getType());
        assertEquals(BloodmageClass.BLOODCURSED_TERRAFORM,
                framework.itemTagger().identify(
                        caster.getInventory().getItem(5)).orElseThrow());
    }

    @Test
    void meleePoisonAffectsOnlyCurrentEnemies() {
        server.getPluginManager().callEvent(melee(caster, enemy));
        assertNotNull(enemy.getPotionEffect(PotionEffectType.POISON));
        assertEquals(40, enemy.getPotionEffect(PotionEffectType.POISON).getDuration());

        server.getPluginManager().callEvent(melee(caster, ally));
        assertNull(ally.getPotionEffect(PotionEffectType.POISON));

        framework.players().activate(caster.getUniqueId(), OfficialClassIds.CIVILIAN);
        farEnemy.teleport(new Location(world, 2.5D, 65.0D, 0.5D));
        server.getPluginManager().callEvent(melee(caster, farEnemy));
        assertNull(farEnemy.getPotionEffect(PotionEffectType.POISON));
    }

    @Test
    void corruptUsesTheExactEnemySphereAndDoesNotStack() {
        caster.setHealth(20.0D);
        interact(4);

        assertEquals(16.0D, enemy.getAttribute(Attribute.MAX_HEALTH).getValue());
        assertNotNull(enemy.getPotionEffect(PotionEffectType.WITHER));
        assertEquals(100, enemy.getPotionEffect(PotionEffectType.WITHER).getDuration());
        assertEquals(20.0D, ally.getAttribute(Attribute.MAX_HEALTH).getValue());
        assertEquals(20.0D, farEnemy.getAttribute(Attribute.MAX_HEALTH).getValue());
        assertEquals(1, bloodmage.activeCorruptionCount());

        interact(4);
        assertEquals(16.0D, enemy.getAttribute(Attribute.MAX_HEALTH).getValue());
        assertEquals(1, bloodmage.activeCorruptionCount());
    }

    @Test
    void corruptRestoresMaximumHealthWithoutHealingAndCleansOnDeath() {
        enemy.setHealth(20.0D);
        interact(4);
        assertEquals(16.0D, enemy.getHealth());

        server.getScheduler().performTicks(100L);
        assertEquals(20.0D, enemy.getAttribute(Attribute.MAX_HEALTH).getValue());
        assertEquals(16.0D, enemy.getHealth());
        assertEquals(0, bloodmage.activeCorruptionCount());

        interact(4);
        assertEquals(16.0D, enemy.getAttribute(Attribute.MAX_HEALTH).getValue());
        server.getPluginManager().callEvent(death(enemy));
        assertEquals(20.0D, enemy.getAttribute(Attribute.MAX_HEALTH).getValue());
        assertEquals(0, bloodmage.activeCorruptionCount());
    }

    @Test
    void terraformMutatesTwoLayersButPreservesProtectedRoundObjects() {
        interact(5);

        assertEquals(Material.CRIMSON_NYLIUM, world.getBlockAt(0, 64, 0).getType());
        assertEquals(Material.NETHERRACK, world.getBlockAt(0, 63, 0).getType());
        assertEquals(Material.GRASS_BLOCK, world.getBlockAt(1, 64, 0).getType());
        assertEquals(1, bloodmage.terraformZoneCount());
        assertEquals(161, bloodmage.mutatedBlockCount());
    }

    @Test
    void enemiesAlreadyInsideReceiveTenSecondsOfInitialImmunity() {
        interact(5);

        server.getScheduler().performTicks(200L);
        assertNull(enemy.getPotionEffect(PotionEffectType.DARKNESS));
        server.getScheduler().performTicks(5L);
        assertNotNull(enemy.getPotionEffect(PotionEffectType.DARKNESS));
        assertNotNull(enemy.getPotionEffect(PotionEffectType.HUNGER));
        assertNotNull(enemy.getPotionEffect(PotionEffectType.WITHER));
        assertNull(ally.getPotionEffect(PotionEffectType.DARKNESS));
    }

    @Test
    void enemiesEnteringLaterAreAffectedOnTheNextPulse() {
        interact(5);
        farEnemy.teleport(new Location(world, 2.5D, 65.0D, 0.5D));

        server.getScheduler().performTicks(5L);
        assertNotNull(farEnemy.getPotionEffect(PotionEffectType.DARKNESS));
        assertNotNull(farEnemy.getPotionEffect(PotionEffectType.HUNGER));
        assertNotNull(farEnemy.getPotionEffect(PotionEffectType.WITHER));
    }

    @Test
    void cursedTerrainSurvivesClassExitAndRoundEndRestoresIt() {
        interact(5);
        framework.players().activate(caster.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertEquals(Material.CRIMSON_NYLIUM, world.getBlockAt(0, 64, 0).getType());

        framework.endRound();
        assertEquals(Material.GRASS_BLOCK, world.getBlockAt(0, 64, 0).getType());
        assertEquals(Material.DIRT, world.getBlockAt(0, 63, 0).getType());
        assertEquals(0, bloodmage.terraformZoneCount());
        assertEquals(0, bloodmage.mutatedBlockCount());
    }

    @Test
    void cursedTerrainRestoresWhenItsConfiguredLifetimeExpires() {
        interact(5);

        server.getScheduler().performTicks(399L);
        assertEquals(Material.CRIMSON_NYLIUM, world.getBlockAt(0, 64, 0).getType());
        server.getScheduler().performTicks(1L);

        assertEquals(Material.GRASS_BLOCK, world.getBlockAt(0, 64, 0).getType());
        assertEquals(Material.DIRT, world.getBlockAt(0, 63, 0).getType());
        assertEquals(0, bloodmage.terraformZoneCount());
        assertEquals(0, bloodmage.mutatedBlockCount());
    }

    @Test
    void resourceRegenerationReleasesAndRestoresOneMutatedBlock() {
        interact(5);
        Location resource = world.getBlockAt(0, 64, 0).getLocation();

        framework.onResourceRegeneration(resource);

        assertEquals(Material.GRASS_BLOCK, world.getBlockAt(0, 64, 0).getType());
        assertEquals(160, bloodmage.mutatedBlockCount());
    }

    private void createGround() {
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                world.getBlockAt(x, 64, z).setType(Material.GRASS_BLOCK, false);
                world.getBlockAt(x, 63, z).setType(Material.DIRT, false);
            }
        }
    }

    private PlayerMock addPlayer(
            String name,
            double x,
            double y,
            double z,
            TeamId team
    ) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, y, z));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private PlayerInteractEvent interact(int slot) {
        caster.getInventory().setHeldItemSlot(slot);
        PlayerInteractEvent event = new PlayerInteractEvent(
                caster,
                Action.RIGHT_CLICK_AIR,
                caster.getInventory().getItemInMainHand(),
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        assertEquals(Event.Result.DENY, event.useItemInHand());
        return event;
    }

    @SuppressWarnings("removal")
    private static EntityDamageByEntityEvent melee(PlayerMock attacker, PlayerMock target) {
        return new EntityDamageByEntityEvent(
                attacker,
                target,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageSource.builder(DamageType.PLAYER_ATTACK)
                        .withCausingEntity(attacker)
                        .withDirectEntity(attacker)
                        .build(),
                3.0D);
    }

    private static PlayerDeathEvent death(PlayerMock player) {
        return new PlayerDeathEvent(
                player,
                DamageSource.builder(DamageType.GENERIC).build(),
                new ArrayList<>(),
                0,
                Component.empty(),
                false);
    }
}
