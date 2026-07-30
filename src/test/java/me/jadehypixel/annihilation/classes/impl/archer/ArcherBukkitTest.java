package me.jadehypixel.annihilation.classes.impl.archer;

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;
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
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ArcherBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock archerPlayer;
    private PlayerMock enemy;
    private PlayerMock ally;
    private PluginMock plugin;
    private ArcherClass archer;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        archerPlayer = server.addPlayer("ArcherTester");
        enemy = server.addPlayer("EnemyTester");
        ally = server.addPlayer("AllyTester");
        archerPlayer.teleport(new Location(world, 0.0D, 65.0D, 0.0D));
        enemy.teleport(new Location(world, 3.0D, 65.0D, 0.0D));
        ally.teleport(new Location(world, -3.0D, 65.0D, 0.0D));
        teams.put(archerPlayer.getUniqueId(), TeamId.RED);
        teams.put(ally.getUniqueId(), TeamId.RED);
        teams.put(enemy.getUniqueId(), TeamId.BLUE);

        archer = new ArcherClass((player, range) ->
                new Location(player.getWorld(), 0.5D, 65.04D, 0.5D));
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(archer);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(500, Set.of(), Set.of(), false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> java.util.Optional.ofNullable(teams.get(playerId)));
        framework.players().select(archerPlayer.getUniqueId(), OfficialClassIds.ARCHER);
        framework.players().activateSelected(archerPlayer.getUniqueId());
        framework.loadouts().apply(archerPlayer, archer.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesPunchBowInfinityArrowAndHealingPotionAndRegistersRecipe() {
        ItemStack bow = archerPlayer.getInventory().getItem(4);
        ItemStack infinityArrow = archerPlayer.getInventory().getItem(5);
        PotionMeta potion = assertInstanceOf(
                PotionMeta.class, archerPlayer.getInventory().getItem(6).getItemMeta());
        ShapedRecipe recipe = assertInstanceOf(
                ShapedRecipe.class,
                server.getRecipe(new NamespacedKey(plugin, "archer_featherless_arrows")));

        assertEquals(1, bow.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.PUNCH));
        assertEquals(ArcherClass.INFINITY_ARROW,
                framework.itemTagger().identify(infinityArrow).orElseThrow());
        assertEquals(PotionType.HEALING, potion.getBasePotionType());
        assertEquals(3, recipe.getResult().getAmount());
    }

    @Test
    @SuppressWarnings("removal") // Bukkit has no public event factory; constructor is required for listener testing.
    void infinityArrowIsNotConsumedAndArcherBowAddsOneBaseDamage() {
        ItemStack bow = archerPlayer.getInventory().getItem(4);
        ItemStack infinityArrow = archerPlayer.getInventory().getItem(5);
        Arrow projectile = world.spawn(archerPlayer.getEyeLocation(), Arrow.class);
        projectile.setShooter(archerPlayer);
        PlayerLaunchProjectileEvent launch =
                new PlayerLaunchProjectileEvent(archerPlayer, infinityArrow, projectile);
        server.getPluginManager().callEvent(launch);
        EntityShootBowEvent shoot = new EntityShootBowEvent(
                archerPlayer,
                bow,
                infinityArrow,
                projectile,
                EquipmentSlot.HAND,
                1.0F,
                true);
        server.getPluginManager().callEvent(shoot);

        assertFalse(launch.shouldConsume());
        archerPlayer.getInventory().setItem(5, null);
        server.getScheduler().performTicks(1L);
        assertEquals(
                ArcherClass.INFINITY_ARROW,
                framework.itemTagger().identify(
                        archerPlayer.getInventory().getItem(5))
                        .orElseThrow());
        EntityDamageByEntityEvent damage = new EntityDamageByEntityEvent(
                projectile,
                enemy,
                EntityDamageEvent.DamageCause.PROJECTILE,
                DamageSource.builder(DamageType.ARROW)
                        .withCausingEntity(archerPlayer)
                        .withDirectEntity(projectile)
                        .build(),
                5.0D);
        server.getPluginManager().callEvent(damage);
        assertEquals(6.0D, damage.getDamage());
    }

    @Test
    void rainOfArrowsStartsItsCooldownAndSpawnsTheConfiguredVolley() {
        Location aiming = archerPlayer.getLocation();
        aiming.setDirection(new org.bukkit.util.Vector(0.0D, -1.0D, 0.0D));
        archerPlayer.teleport(aiming);
        world.getBlockAt(0, 64, 0).setType(Material.STONE);
        ItemStack bow = archerPlayer.getInventory().getItem(4);
        selectNextShot(bow);
        Arrow projectile = world.spawn(archerPlayer.getEyeLocation(), Arrow.class);
        projectile.setShooter(archerPlayer);
        server.getPluginManager().callEvent(new EntityShootBowEvent(
                archerPlayer,
                bow,
                archerPlayer.getInventory().getItem(5),
                projectile,
                EquipmentSlot.HAND,
                1.0F,
                false));
        server.getScheduler().performTicks(1L);

        assertEquals(17, world.getEntitiesByClass(Arrow.class).size());
        assertEquals(1, framework.cooldowns().activeCount());
    }

    @Test
    void poisonShotCreatesACloudThatOnlyAffectsEnemies() {
        ItemStack bow = archerPlayer.getInventory().getItem(4);
        selectNextShot(bow);
        selectNextShot(bow);
        Arrow projectile = world.spawn(archerPlayer.getEyeLocation(), Arrow.class);
        projectile.setShooter(archerPlayer);
        server.getPluginManager().callEvent(new EntityShootBowEvent(
                archerPlayer,
                bow,
                archerPlayer.getInventory().getItem(5),
                projectile,
                EquipmentSlot.HAND,
                1.0F,
                false));
        server.getPluginManager().callEvent(new ProjectileHitEvent(projectile, null, null, null));

        AreaEffectCloud cloud = world.getEntitiesByClass(AreaEffectCloud.class).stream()
                .findFirst()
                .orElse(null);
        assertNotNull(cloud);
        assertEquals(200, cloud.getCustomEffects().getFirst().getDuration());
        List<LivingEntity> affected = new ArrayList<>(List.of(enemy, ally));
        server.getPluginManager().callEvent(new AreaEffectCloudApplyEvent(cloud, affected));

        assertEquals(List.of(enemy), affected);
    }

    private void selectNextShot(ItemStack bow) {
        server.getPluginManager().callEvent(new PlayerInteractEvent(
                archerPlayer,
                Action.LEFT_CLICK_AIR,
                bow,
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND));
    }
}
