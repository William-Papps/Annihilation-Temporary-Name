package me.jadehypixel.annihilation.classes.impl.healer;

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
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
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
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HealerBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock healerPlayer;
    private PlayerMock lowAlly;
    private PlayerMock midAlly;
    private PlayerMock highAlly;
    private PlayerMock otherHealer;
    private PlayerMock enemy;
    private HealerClass healer;
    private ClassFramework framework;
    private int awardedExperience;
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private final AtomicReference<PlayerMock> directTarget = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        healerPlayer = addPlayer("HealerTester", 0.0D, TeamId.RED);
        lowAlly = addPlayer("LowAlly", 2.0D, TeamId.RED);
        midAlly = addPlayer("MidAlly", 3.0D, TeamId.RED);
        highAlly = addPlayer("HighAlly", 4.0D, TeamId.RED);
        otherHealer = addPlayer("OtherHealer", 5.0D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 1.0D, TeamId.BLUE);

        healer = new HealerClass((source, range) -> Optional.ofNullable(directTarget.get()));
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(healer);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(10_000, Set.of(), Set.of(), false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)),
                (player, amount, reason) -> awardedExperience += amount);
        framework.players().select(healerPlayer.getUniqueId(), OfficialClassIds.HEALER);
        framework.players().activateSelected(healerPlayer.getUniqueId());
        framework.players().select(otherHealer.getUniqueId(), OfficialClassIds.HEALER);
        framework.players().activateSelected(otherHealer.getUniqueId());
        framework.loadouts().apply(healerPlayer, healer.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTaggedBloodBagLoadout() {
        assertEquals(Material.POPPED_CHORUS_FRUIT,
                healerPlayer.getInventory().getItem(4).getType());
        assertEquals(HealerClass.BLOOD_BAG, framework.itemTagger()
                .identify(healerPlayer.getInventory().getItem(4)).orElseThrow());
    }

    @Test
    void areaHealSelectsThreeLowestAlliesAndShortensOtherHealerRegeneration() {
        healerPlayer.setHealth(2.0D);
        lowAlly.setHealth(4.0D);
        otherHealer.setHealth(6.0D);
        midAlly.setHealth(8.0D);
        highAlly.setHealth(10.0D);
        enemy.setHealth(1.0D);

        PlayerInteractEvent event = interact(Action.RIGHT_CLICK_AIR);
        server.getPluginManager().callEvent(event);

        assertEquals(Event.Result.DENY, event.useItemInHand());
        assertRegeneration(lowAlly, 60);
        assertRegeneration(midAlly, 60);
        assertRegeneration(otherHealer, 30);
        assertNull(highAlly.getPotionEffect(PotionEffectType.REGENERATION));
        assertNull(enemy.getPotionEffect(PotionEffectType.REGENERATION));
        assertNull(healerPlayer.getPotionEffect(PotionEffectType.REGENERATION));
        assertEffect(healerPlayer, PotionEffectType.WEAKNESS, 100, 0);
        assertEquals(6, awardedExperience);
        assertEquals(1, framework.cooldowns().activeCount());
    }

    @Test
    void directHealRestoresFifteenCleansesBothAndAppliesFifteenSecondWeakness() {
        directTarget.set(lowAlly);
        lowAlly.setHealth(4.0D);
        lowAlly.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 200, 0));
        healerPlayer.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 200, 0));
        healerPlayer.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 200, 0));

        PlayerInteractEvent event = interact(Action.LEFT_CLICK_AIR);
        server.getPluginManager().callEvent(event);

        assertEquals(Event.Result.DENY, event.useItemInHand());
        assertEquals(19.0D, lowAlly.getHealth());
        assertNull(lowAlly.getPotionEffect(PotionEffectType.POISON));
        assertNull(healerPlayer.getPotionEffect(PotionEffectType.BLINDNESS));
        assertNotNull(healerPlayer.getPotionEffect(PotionEffectType.SPEED));
        assertEffect(healerPlayer, PotionEffectType.WEAKNESS, 300, 0);
        assertEquals(2, awardedExperience);
        assertEquals(1, framework.cooldowns().activeCount());
    }

    @Test
    void bothActionsShareTheCooldownAndEnemyTargetsDoNotActivateDirectHeal() {
        directTarget.set(enemy);
        PlayerInteractEvent invalid = interact(Action.LEFT_CLICK_AIR);
        server.getPluginManager().callEvent(invalid);
        assertEquals(Event.Result.DEFAULT, invalid.useItemInHand());
        assertEquals(0, framework.cooldowns().activeCount());

        server.getPluginManager().callEvent(interact(Action.RIGHT_CLICK_AIR));
        double before = lowAlly.getHealth();
        directTarget.set(lowAlly);
        server.getPluginManager().callEvent(interact(Action.LEFT_CLICK_AIR));

        assertEquals(before, lowAlly.getHealth());
        assertEquals(1, framework.cooldowns().activeCount());
    }

    @Test
    void healthDisplayShowsNearbyAlliesAndZeroForEnemiesThenCleansUp() {
        lowAlly.setHealth(7.5D);
        server.getScheduler().performTicks(1L);

        Objective objective = healerPlayer.getScoreboard()
                .getObjective(HealerClass.HEALTH_OBJECTIVE);
        assertNotNull(objective);
        assertEquals(DisplaySlot.BELOW_NAME, objective.getDisplaySlot());
        assertEquals(8, objective.getScore(lowAlly.getName()).getScore());
        assertEquals(0, objective.getScore(enemy.getName()).getScore());

        highAlly.teleport(new Location(world, 20.0D, 65.0D, 0.0D));
        server.getScheduler().performTicks(5L);
        assertFalse(objective.getScore(highAlly.getName()).isScoreSet());

        framework.players().activate(healerPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertNull(healerPlayer.getScoreboard().getObjective(HealerClass.HEALTH_OBJECTIVE));
    }

    @Test
    void roundEndClearsSharedCooldownAndHealthDisplay() {
        server.getPluginManager().callEvent(interact(Action.RIGHT_CLICK_AIR));
        server.getScheduler().performTicks(1L);
        assertEquals(1, framework.cooldowns().activeCount());
        assertNotNull(healerPlayer.getScoreboard().getObjective(HealerClass.HEALTH_OBJECTIVE));

        framework.endRound();

        assertEquals(0, framework.cooldowns().activeCount());
        assertNull(healerPlayer.getScoreboard().getObjective(HealerClass.HEALTH_OBJECTIVE));
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 65.0D, 0.0D));
        player.setScoreboard(server.getScoreboardManager().getNewScoreboard());
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private PlayerInteractEvent interact(Action action) {
        return new PlayerInteractEvent(
                healerPlayer,
                action,
                healerPlayer.getInventory().getItem(4),
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
    }

    private static void assertRegeneration(PlayerMock player, int duration) {
        assertEffect(player, PotionEffectType.REGENERATION, duration, 2);
    }

    private static void assertEffect(
            PlayerMock player,
            PotionEffectType type,
            int duration,
            int amplifier
    ) {
        PotionEffect effect = player.getPotionEffect(type);
        assertNotNull(effect);
        assertEquals(duration, effect.getDuration());
        assertEquals(amplifier, effect.getAmplifier());
    }
}
