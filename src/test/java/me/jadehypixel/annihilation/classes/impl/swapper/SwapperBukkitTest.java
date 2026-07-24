package me.jadehypixel.annihilation.classes.impl.swapper;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.movement.MovementImmunityService;
import me.jadehypixel.annihilation.movement.PlayerPositionSwapService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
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

import java.time.Duration;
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

class SwapperBukkitTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock caster;
    private PlayerMock secondCaster;
    private PlayerMock enemy;
    private PlayerMock ally;
    private SwapperClass swapper;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private final Map<UUID, PlayerMock> targets = new HashMap<>();
    private final Set<UUID> illegalOrigins = new java.util.HashSet<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        caster = addPlayer("SwapperTester", 0.0D, TeamId.RED);
        secondCaster = addPlayer("SecondSwapper", -8.0D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 10.0D, TeamId.BLUE);
        ally = addPlayer("AllyTester", 4.0D, TeamId.RED);
        caster.setRotation(-90.0F, 5.0F);
        enemy.setRotation(90.0F, -10.0F);
        targets.put(caster.getUniqueId(), enemy);
        targets.put(secondCaster.getUniqueId(), enemy);

        swapper = new SwapperClass(
                (player, range) -> Optional.ofNullable(targets.get(player.getUniqueId())),
                player -> !illegalOrigins.contains(player.getUniqueId()),
                new PlayerPositionSwapService());
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(swapper);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        0,
                        Set.of(OfficialClassIds.SWAPPER),
                        Set.of(),
                        false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)),
                (attacker, target, damage) -> {
                });
        activateSwapper(caster, Color.RED);
        activateSwapper(secondCaster, Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTaggedCatDiscWithTheCompleteCommonLoadout() {
        ItemStack item = caster.getInventory().getItem(4);

        assertEquals(Material.MUSIC_DISC_CAT, item.getType());
        assertEquals(SwapperClass.SWAPPER,
                framework.itemTagger().identify(item).orElseThrow());
        assertEquals(Material.WOODEN_SHOVEL,
                caster.getInventory().getItem(3).getType());
        assertEquals(Material.AIR,
                caster.getInventory().getItemInOffHand().getType());
    }

    @Test
    void successfulSwapExchangesCoordinatesAndAppliesCurrentEffects() {
        PlayerInteractEvent interaction = use(caster, Action.RIGHT_CLICK_AIR);

        assertEquals(Event.Result.DENY, interaction.useItemInHand());
        assertEquals(Event.Result.DENY, interaction.useInteractedBlock());
        assertEquals(10.0D, caster.getLocation().getX(), 1.0E-9D);
        assertEquals(0.0D, enemy.getLocation().getX(), 1.0E-9D);
        assertEquals(-90.0F, caster.getLocation().getYaw(), 1.0E-6F);
        assertEquals(90.0F, enemy.getLocation().getYaw(), 1.0E-6F);
        assertEffect(caster, PotionEffectType.ABSORPTION, 1, 100);
        assertEffect(enemy, PotionEffectType.ABSORPTION, 1, 100);
        assertEffect(enemy, PotionEffectType.SLOWNESS, 1, 60);
        assertTrue(framework.fallDamageImmunities().isImmune(enemy.getUniqueId()));
        assertFalse(framework.fallDamageImmunities().isImmune(caster.getUniqueId()));
        assertFalse(framework.cooldowns().isReady(abilityCooldown(caster)));
        assertFalse(framework.cooldowns().isReady(targetImmunity(enemy)));
    }

    @Test
    void onlyTargetIgnoresFallsForExactlyTenSeconds() {
        use(caster, Action.RIGHT_CLICK_AIR);

        EntityDamageEvent targetFall = fall(enemy);
        EntityDamageEvent casterFall = fall(caster);
        server.getPluginManager().callEvent(targetFall);
        server.getPluginManager().callEvent(casterFall);
        assertTrue(targetFall.isCancelled());
        assertFalse(casterFall.isCancelled());

        server.getScheduler().performTicks(199L);
        EntityDamageEvent protectedFall = fall(enemy);
        server.getPluginManager().callEvent(protectedFall);
        assertTrue(protectedFall.isCancelled());

        server.getScheduler().performTicks(1L);
        EntityDamageEvent expiredFall = fall(enemy);
        server.getPluginManager().callEvent(expiredFall);
        assertFalse(expiredFall.isCancelled());
        assertFalse(framework.fallDamageImmunities().isImmune(enemy.getUniqueId()));
    }

    @Test
    void targetImmunityBlocksASecondSwapperGloballyWithoutCooldown() {
        use(caster, Action.RIGHT_CLICK_AIR);
        Location enemyAfterFirst = enemy.getLocation().clone();

        use(secondCaster, Action.RIGHT_CLICK_AIR);

        assertEquals(enemyAfterFirst, enemy.getLocation());
        assertTrue(framework.cooldowns().isReady(abilityCooldown(secondCaster)));
        Duration remaining = framework.cooldowns().remaining(targetImmunity(enemy));
        assertTrue(remaining.compareTo(Duration.ofSeconds(2)) > 0);
        assertTrue(remaining.compareTo(Duration.ofSeconds(3)) <= 0);
    }

    @Test
    void invisibleAndMovementImmuneEnemiesAreRejectedWithoutCooldown() {
        enemy.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 200, 0));
        use(caster, Action.RIGHT_CLICK_AIR);
        assertEquals(0.0D, caster.getLocation().getX(), 1.0E-9D);
        assertTrue(framework.cooldowns().isReady(abilityCooldown(caster)));

        enemy.removePotionEffect(PotionEffectType.INVISIBILITY);
        MovementImmunityService.Registration immunity =
                framework.movementImmunities().grant(enemy.getUniqueId());
        use(caster, Action.RIGHT_CLICK_AIR);
        assertEquals(0.0D, caster.getLocation().getX(), 1.0E-9D);
        assertTrue(framework.cooldowns().isReady(abilityCooldown(caster)));
        immunity.close();
    }

    @Test
    void illegalOriginAllyAndLeftClickDoNotConsumeCooldown() {
        illegalOrigins.add(caster.getUniqueId());
        use(caster, Action.RIGHT_CLICK_AIR);
        assertTrue(framework.cooldowns().isReady(abilityCooldown(caster)));

        illegalOrigins.clear();
        targets.put(caster.getUniqueId(), ally);
        use(caster, Action.RIGHT_CLICK_AIR);
        assertTrue(framework.cooldowns().isReady(abilityCooldown(caster)));

        PlayerInteractEvent leftClick = use(caster, Action.LEFT_CLICK_AIR);
        assertEquals(Event.Result.DEFAULT, leftClick.useItemInHand());
        assertTrue(framework.cooldowns().isReady(abilityCooldown(caster)));
    }

    @Test
    void strongerExistingAbsorptionIsNeverReplacedOrRemoved() {
        caster.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 600, 3));

        use(caster, Action.RIGHT_CLICK_AIR);
        server.getScheduler().performTicks(100L);

        assertEffect(caster, PotionEffectType.ABSORPTION, 3, 499);
    }

    @Test
    void cancelledTeleportDoesNotStartAnySwapperState() {
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onTeleport(PlayerTeleportEvent event) {
                if (event.getPlayer().equals(enemy)) {
                    event.setCancelled(true);
                }
            }
        }, plugin);

        use(caster, Action.RIGHT_CLICK_AIR);

        assertEquals(0.0D, caster.getLocation().getX(), 1.0E-9D);
        assertEquals(10.0D, enemy.getLocation().getX(), 1.0E-9D);
        assertTrue(framework.cooldowns().isReady(abilityCooldown(caster)));
        assertTrue(framework.cooldowns().isReady(targetImmunity(enemy)));
        assertFalse(framework.fallDamageImmunities().isImmune(enemy.getUniqueId()));
        assertNull(enemy.getPotionEffect(PotionEffectType.SLOWNESS));
    }

    @Test
    void roundEndClearsCooldownAndFallProtection() {
        use(caster, Action.RIGHT_CLICK_AIR);

        framework.endRound();

        assertTrue(framework.cooldowns().isReady(abilityCooldown(caster)));
        assertTrue(framework.cooldowns().isReady(targetImmunity(enemy)));
        assertFalse(framework.fallDamageImmunities().isImmune(enemy.getUniqueId()));
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private void activateSwapper(PlayerMock player, Color color) {
        framework.players().select(player.getUniqueId(), OfficialClassIds.SWAPPER);
        framework.players().activateSelected(player.getUniqueId());
        framework.loadouts().apply(player, swapper.loadout(), Map.of(), color);
    }

    private PlayerInteractEvent use(PlayerMock player, Action action) {
        PlayerInteractEvent event = new PlayerInteractEvent(
                player,
                action,
                player.getInventory().getItem(4),
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private static CooldownKey abilityCooldown(PlayerMock player) {
        return new CooldownKey(
                OfficialClassIds.SWAPPER,
                "swap",
                CooldownScope.PLAYER,
                player.getUniqueId().toString());
    }

    private static CooldownKey targetImmunity(PlayerMock player) {
        return new CooldownKey(
                OfficialClassIds.SWAPPER,
                "target_immunity",
                CooldownScope.TARGET,
                player.getUniqueId().toString());
    }

    private static void assertEffect(
            PlayerMock player,
            PotionEffectType type,
            int amplifier,
            int minimumDuration
    ) {
        PotionEffect effect = player.getPotionEffect(type);
        assertNotNull(effect);
        assertEquals(amplifier, effect.getAmplifier());
        assertTrue(effect.getDuration() >= minimumDuration);
    }

    @SuppressWarnings("removal")
    private static EntityDamageEvent fall(PlayerMock player) {
        return new EntityDamageEvent(
                player,
                EntityDamageEvent.DamageCause.FALL,
                DamageSource.builder(DamageType.FALL).build(),
                10.0D);
    }
}
