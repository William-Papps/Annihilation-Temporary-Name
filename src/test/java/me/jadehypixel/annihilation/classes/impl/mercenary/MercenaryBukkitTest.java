package me.jadehypixel.annihilation.classes.impl.mercenary;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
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
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MercenaryBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock mercenaryPlayer;
    private PlayerMock ally;
    private PlayerMock enemy;
    private PlayerMock otherTeam;
    private MercenaryClass mercenary;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private final AtomicReference<PlayerMock> selectedTarget = new AtomicReference<>();
    private final AtomicInteger signals = new AtomicInteger();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        mercenaryPlayer = addPlayer("MercenaryTester", 0.0D, TeamId.RED);
        ally = addPlayer("AllyTester", 2.0D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 4.0D, TeamId.BLUE);
        otherTeam = addPlayer("OtherTeamTester", 6.0D, TeamId.GREEN);

        plugin.getConfig().set("classes.mercenary.mark.duration-seconds", 1);
        plugin.getConfig().set("classes.mercenary.mark.target-immunity-seconds", 1);
        plugin.getConfig().set("classes.mercenary.mark.user-cooldown-seconds", 0);
        plugin.getConfig().set("classes.mercenary.mark.final-damage-multiplier", 1.3D);

        mercenary = new MercenaryClass(
                (source, range) -> Optional.ofNullable(selectedTarget.get()),
                target -> signals.incrementAndGet());
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(mercenary);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(20_000, Set.of(), Set.of(), false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)));
        framework.players().select(mercenaryPlayer.getUniqueId(), OfficialClassIds.MERCENARY);
        framework.players().activateSelected(mercenaryPlayer.getUniqueId());
        framework.loadouts().apply(mercenaryPlayer, mercenary.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesOfficialChainHelmetAndTaggedSkeletonSkull() {
        assertEquals(Material.CHAINMAIL_HELMET,
                mercenaryPlayer.getInventory().getHelmet().getType());
        ItemStack mark = mercenaryPlayer.getInventory().getItem(4);
        assertEquals(Material.SKELETON_SKULL, mark.getType());
        assertEquals(MercenaryClass.MARK, framework.itemTagger().identify(mark).orElseThrow());
    }

    @Test
    void rightClickMarksEnemyAndOnlyMarkingTeamGetsFinalDamageMultiplier() {
        selectedTarget.set(enemy);
        PlayerInteractEvent interaction = mark();

        assertEquals(Event.Result.DENY, interaction.useItemInHand());
        assertEquals(1, signals.get());
        assertNotNull(enemy.getPotionEffect(PotionEffectType.GLOWING));
        assertTrue(mercenary.preventsVanish(enemy.getUniqueId()));

        EntityDamageByEntityEvent alliedDamage = damage(ally, enemy, 10.0D);
        server.getPluginManager().callEvent(alliedDamage);
        assertEquals(13.0D, alliedDamage.getFinalDamage(), 0.000_001D);

        EntityDamageByEntityEvent otherDamage = damage(otherTeam, enemy, 10.0D);
        server.getPluginManager().callEvent(otherDamage);
        assertEquals(10.0D, otherDamage.getFinalDamage(), 0.000_001D);
    }

    @Test
    void activeMarkAndFollowingImmunityRejectRemarkWithoutStartingAUse() {
        selectedTarget.set(enemy);
        mark();
        mark();
        assertEquals(1, signals.get());

        server.getScheduler().performTicks(20L);
        assertFalse(enemy.hasPotionEffect(PotionEffectType.GLOWING));
        assertFalse(mercenary.preventsVanish(enemy.getUniqueId()));
        mark();
        assertEquals(1, signals.get());

        framework.cooldowns().clear(
                CooldownScope.TARGET, enemy.getUniqueId().toString());
        mark();
        assertEquals(2, signals.get());
    }

    @Test
    void invalidTargetsDoNotStartCooldownAndUnarmoredInvisibilityIsRejected() {
        selectedTarget.set(ally);
        mark();
        assertEquals(0, signals.get());
        assertEquals(0, framework.cooldowns().activeCount());

        enemy.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 200, 0));
        selectedTarget.set(enemy);
        mark();
        assertEquals(0, signals.get());
        assertEquals(0, framework.cooldowns().activeCount());

        enemy.getInventory().setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
        mark();
        assertEquals(1, signals.get());
    }

    @Test
    void markSurvivesMarkerClassChangeButRoundEndClearsIt() {
        selectedTarget.set(enemy);
        mark();
        framework.players().activate(mercenaryPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);

        EntityDamageByEntityEvent activeDamage = damage(ally, enemy, 10.0D);
        server.getPluginManager().callEvent(activeDamage);
        assertEquals(13.0D, activeDamage.getFinalDamage(), 0.000_001D);

        framework.endRound();
        assertNull(enemy.getPotionEffect(PotionEffectType.GLOWING));
        EntityDamageByEntityEvent afterRound = damage(ally, enemy, 10.0D);
        server.getPluginManager().callEvent(afterRound);
        assertEquals(10.0D, afterRound.getFinalDamage(), 0.000_001D);
        assertEquals(0, framework.cooldowns().activeCount());
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private PlayerInteractEvent mark() {
        PlayerInteractEvent event = new PlayerInteractEvent(
                mercenaryPlayer,
                Action.RIGHT_CLICK_AIR,
                mercenaryPlayer.getInventory().getItem(4),
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    @SuppressWarnings("removal")
    private EntityDamageByEntityEvent damage(PlayerMock attacker, PlayerMock target, double amount) {
        return new EntityDamageByEntityEvent(
                attacker,
                target,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageSource.builder(DamageType.PLAYER_ATTACK)
                        .withCausingEntity(attacker)
                        .withDirectEntity(attacker)
                        .build(),
                amount);
    }
}
