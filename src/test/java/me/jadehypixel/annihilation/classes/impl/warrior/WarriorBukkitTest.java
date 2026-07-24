package me.jadehypixel.annihilation.classes.impl.warrior;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WarriorBukkitTest {
    private ServerMock server;
    private PlayerMock player;
    private PlayerMock enemy;
    private WarriorClass warrior;
    private ClassFramework framework;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        WorldMock world = server.addSimpleWorld("world");
        player = server.addPlayer("WarriorTester");
        enemy = server.addPlayer("EnemyTester");
        player.teleport(new Location(world, 0.0D, 65.0D, 0.0D));
        enemy.teleport(new Location(world, 2.0D, 65.0D, 0.0D));

        warrior = new WarriorClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(warrior);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(2_000, Set.of(), Set.of(), false),
                NexusTargetProvider.empty(),
                ignored -> {
                });
        framework.players().select(player.getUniqueId(), OfficialClassIds.WARRIOR);
        framework.players().activateSelected(player.getUniqueId());
        framework.loadouts().apply(player, warrior.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTaggedFrenzyAndInstantHealthOne() {
        ItemStack frenzy = player.getInventory().getItem(4);
        PotionMeta potion = assertInstanceOf(
                PotionMeta.class, player.getInventory().getItem(5).getItemMeta());

        assertEquals(Material.BLAZE_POWDER, frenzy.getType());
        assertEquals(WarriorClass.FRENZY, framework.itemTagger().identify(frenzy).orElseThrow());
        assertEquals(PotionType.HEALING, potion.getBasePotionType());
    }

    @Test
    void passiveAndFrenzyBonusesApplyOnlyToDirectMeleeWeaponHits() {
        player.getInventory().setHeldItemSlot(0);
        EntityDamageByEntityEvent passive = damageEvent(player, 5.0D);
        server.getPluginManager().callEvent(passive);
        assertEquals(6.0D, passive.getDamage());

        activateFrenzy();
        EntityDamageByEntityEvent active = damageEvent(player, 5.0D);
        server.getPluginManager().callEvent(active);
        assertEquals(7.0D, active.getDamage());

        player.getInventory().setItemInMainHand(new ItemStack(Material.BOW));
        EntityDamageByEntityEvent bowAsMelee = damageEvent(player, 5.0D);
        server.getPluginManager().callEvent(bowAsMelee);
        assertEquals(5.0D, bowAsMelee.getDamage());
    }

    @Test
    void frenzyGivesSpeedAndHealsTwoEveryFourSecondsForSixTotal() {
        player.setHealth(10.0D);
        activateFrenzy();

        assertEquals(0, player.getPotionEffect(PotionEffectType.SPEED).getAmplifier());
        assertEquals(1, framework.cooldowns().activeCount());
        server.getScheduler().performTicks(80L);
        assertEquals(12.0D, player.getHealth());
        server.getScheduler().performTicks(160L);
        assertEquals(16.0D, player.getHealth());

        player.getInventory().setHeldItemSlot(0);
        EntityDamageByEntityEvent afterDuration = damageEvent(player, 5.0D);
        server.getPluginManager().callEvent(afterDuration);
        assertEquals(6.0D, afterDuration.getDamage());
    }

    @Test
    void classChangeStopsFrenzyWithoutClearingItsCooldown() {
        activateFrenzy();
        assertTrue(player.hasPotionEffect(PotionEffectType.SPEED));

        framework.players().activate(player.getUniqueId(), OfficialClassIds.CIVILIAN);

        assertFalse(player.hasPotionEffect(PotionEffectType.SPEED));
        assertEquals(1, framework.cooldowns().activeCount());
        player.getInventory().setHeldItemSlot(0);
        EntityDamageByEntityEvent damage = damageEvent(player, 5.0D);
        server.getPluginManager().callEvent(damage);
        assertEquals(5.0D, damage.getDamage());

        framework.endRound();
        assertEquals(0, framework.cooldowns().activeCount());
        assertNull(player.getPotionEffect(PotionEffectType.SPEED));
    }

    private void activateFrenzy() {
        PlayerInteractEvent event = new PlayerInteractEvent(
                player,
                Action.RIGHT_CLICK_AIR,
                player.getInventory().getItem(4),
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        assertEquals(Event.Result.DENY, event.useItemInHand());
    }

    @SuppressWarnings("removal") // Bukkit has no public event factory; constructor is required for listener testing.
    private EntityDamageByEntityEvent damageEvent(Player attacker, double amount) {
        return new EntityDamageByEntityEvent(
                attacker,
                enemy,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageSource.builder(DamageType.PLAYER_ATTACK)
                        .withCausingEntity(attacker)
                        .withDirectEntity(attacker)
                        .build(),
                amount);
    }
}
