package me.jadehypixel.annihilation.classes.impl.vampire;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.movement.MovementStatusService;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.team.TeamId;
import me.jadehypixel.annihilation.visibility.PrivateGlowingSession;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Bat;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.PluginDescriptionFile;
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

import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VampireBukkitTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock vampirePlayer;
    private PlayerMock enemy;
    private PlayerMock ally;
    private VampireClass vampire;
    private ClassFramework framework;
    private RecordingGlowingPresenter glowing;
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private final Map<UUID, PlayerMock> selectedTargets = new HashMap<>();
    private final Set<UUID> immobilized = new HashSet<>();
    private final AtomicBoolean safeLanding = new AtomicBoolean(true);

    @BeforeEach
    void setUp() throws Exception {
        server = MockBukkit.mock();
        PluginDescriptionFile description = new PluginDescriptionFile(new StringReader("""
                name: AnnihilationPlugin
                version: '0.1.0-test'
                main: org.mockbukkit.mockbukkit.plugin.PluginMock
                api-version: '1.21'
                authors: [Test]
                """));
        plugin = MockBukkit.loadWith(PluginMock.class, description);
        plugin.getConfig().set("classes.vampire.passive.daytime-chance", 1.0D);
        plugin.getConfig().set("classes.vampire.passive.nighttime-chance", 1.0D);
        world = server.addSimpleWorld("world");
        vampirePlayer = addPlayer("VampireTester", 0.0D, 64.0D, -5.0D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 0.0D, 64.0D, 0.0D, TeamId.BLUE);
        ally = addPlayer("AllyTester", 4.0D, 64.0D, -5.0D, TeamId.RED);
        vampirePlayer.setRotation(0.0F, 12.0F);
        enemy.setRotation(0.0F, 0.0F);
        selectedTargets.put(vampirePlayer.getUniqueId(), enemy);
        glowing = new RecordingGlowingPresenter();

        VampireDispatchLandingValidator paperLanding =
                VampireDispatchLandingValidator.paper();
        vampire = new VampireClass(
                (player, range) -> Optional.ofNullable(
                        selectedTargets.get(player.getUniqueId())),
                (caster, target, distance) -> safeLanding.get()
                        ? paperLanding.destination(caster, target, distance)
                        : Optional.empty(),
                glowing);
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(vampire);
        registry.freeze();
        MovementStatusService statuses = playerId -> immobilized.contains(playerId);
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000,
                        Set.of(OfficialClassIds.VAMPIRE),
                        Set.of(),
                        false),
                NexusTargetProvider.empty(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                NexusHealthService.empty(),
                statuses);
        activateVampire();
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesCurrentTaggedLoadoutWithoutTheHistoricalClock() {
        assertEquals(Material.STONE_SWORD, vampirePlayer.getInventory().getItem(0).getType());
        assertEquals(Material.POTION, vampirePlayer.getInventory().getItem(4).getType());
        ItemStack bloodSense = vampirePlayer.getInventory().getItem(5);
        ItemStack dispatch = vampirePlayer.getInventory().getItem(6);
        assertEquals(Material.MUSIC_DISC_BLOCKS, bloodSense.getType());
        assertEquals(VampireClass.BLOOD_SENSE,
                framework.itemTagger().identify(bloodSense).orElseThrow());
        assertEquals(Material.BLACK_DYE, dispatch.getType());
        assertEquals(VampireClass.INSIDIOUS_DISPATCH,
                framework.itemTagger().identify(dispatch).orElseThrow());
        assertFalse(vampirePlayer.getInventory().contains(Material.CLOCK));
        assertEquals(Material.AIR, vampirePlayer.getInventory().getItemInOffHand().getType());
    }

    @Test
    void directEnemyMeleeAddsExactlyOneFinalDamageAndHealsOneInBothCycles() {
        vampirePlayer.setHealth(10.0D);
        world.setTime(6_000L);
        EntityDamageByEntityEvent daytime = melee(vampirePlayer, enemy, 5.0D);
        server.getPluginManager().callEvent(daytime);
        assertEquals(6.0D, daytime.getFinalDamage(), 0.000_001D);
        assertEquals(11.0D, vampirePlayer.getHealth(), 0.000_001D);

        world.setTime(18_000L);
        EntityDamageByEntityEvent nighttime = melee(vampirePlayer, enemy, 5.0D);
        server.getPluginManager().callEvent(nighttime);
        assertEquals(6.0D, nighttime.getFinalDamage(), 0.000_001D);
        assertEquals(12.0D, vampirePlayer.getHealth(), 0.000_001D);
    }

    @Test
    void passiveIgnoresAlliesProjectilesCancelledHitsAndInactiveVampires() {
        vampirePlayer.setHealth(10.0D);
        EntityDamageByEntityEvent allyHit = melee(vampirePlayer, ally, 5.0D);
        server.getPluginManager().callEvent(allyHit);
        assertEquals(5.0D, allyHit.getFinalDamage(), 0.0D);

        EntityDamageByEntityEvent projectile = damage(
                vampirePlayer, enemy, EntityDamageEvent.DamageCause.PROJECTILE, 5.0D);
        server.getPluginManager().callEvent(projectile);
        assertEquals(5.0D, projectile.getFinalDamage(), 0.0D);

        EntityDamageByEntityEvent cancelled = melee(vampirePlayer, enemy, 5.0D);
        cancelled.setCancelled(true);
        server.getPluginManager().callEvent(cancelled);
        assertEquals(5.0D, cancelled.getFinalDamage(), 0.0D);

        framework.players().activate(vampirePlayer.getUniqueId(), OfficialClassIds.CIVILIAN);
        EntityDamageByEntityEvent inactive = melee(vampirePlayer, enemy, 5.0D);
        server.getPluginManager().callEvent(inactive);
        assertEquals(5.0D, inactive.getFinalDamage(), 0.0D);
        assertEquals(10.0D, vampirePlayer.getHealth(), 0.0D);
    }

    @Test
    void bloodSenseSnapshotsOnlyEligibleEnemiesForExactlyThreeSeconds() {
        PlayerMock sneakingEnemy = addPlayer(
                "SneakingEnemy", 6.0D, 72.0D, 3.0D, TeamId.BLUE);
        sneakingEnemy.setSneaking(true);
        PlayerMock invisibleEnemy = addPlayer(
                "InvisibleEnemy", 1.0D, 64.0D, -5.0D, TeamId.BLUE);
        invisibleEnemy.addPotionEffect(new PotionEffect(
                PotionEffectType.INVISIBILITY, 200, 0));
        PlayerMock tooHigh = addPlayer(
                "TooHigh", 0.0D, 72.1D, -5.0D, TeamId.BLUE);

        PlayerInteractEvent interaction = useBloodSense();

        assertEquals(Event.Result.DENY, interaction.useItemInHand());
        assertTrue(glowing.wasShown(vampirePlayer, enemy, 60));
        assertTrue(glowing.wasShown(vampirePlayer, sneakingEnemy, 60));
        assertFalse(glowing.wasShownTo(invisibleEnemy));
        assertFalse(glowing.wasShownTo(tooHigh));
        assertFalse(glowing.wasShownTo(ally));
        assertFalse(framework.cooldowns().isReady(bloodSenseCooldown()));

        PlayerMock lateEnemy = addPlayer("LateEnemy", 0.0D, 64.0D, -3.0D, TeamId.BLUE);
        assertFalse(glowing.wasShownTo(lateEnemy));
        server.getScheduler().performTicks(59L);
        assertFalse(glowing.wasRestored(enemy));
        server.getScheduler().performTicks(1L);
        assertTrue(glowing.wasRestored(enemy));
        assertTrue(glowing.wasRestored(sneakingEnemy));
    }

    @Test
    void emptyBloodSenseStillConsumesCooldownAndClassChangeRestoresVisibility() {
        teams.put(enemy.getUniqueId(), TeamId.RED);
        useBloodSense();
        assertTrue(glowing.shown.isEmpty());
        assertFalse(framework.cooldowns().isReady(bloodSenseCooldown()));

        framework.cooldowns().clear(OfficialClassIds.VAMPIRE);
        teams.put(enemy.getUniqueId(), TeamId.BLUE);
        useBloodSense();
        assertTrue(glowing.wasShownTo(enemy));

        framework.players().activate(vampirePlayer.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertTrue(glowing.wasRestored(enemy));
    }

    @Test
    void dispatchTeleportsOneBlockBehindAndPreservesTheVampiresView() {
        PlayerInteractEvent interaction = useDispatch();

        assertEquals(Event.Result.DENY, interaction.useItemInHand());
        assertEquals(0.0D, vampirePlayer.getLocation().getX(), 1.0E-9D);
        assertEquals(-1.0D, vampirePlayer.getLocation().getZ(), 1.0E-9D);
        assertEquals(12.0F, vampirePlayer.getLocation().getPitch(), 1.0E-6F);
        assertEquals(0.0F, vampirePlayer.getLocation().getYaw(), 1.0E-6F);
        assertFalse(framework.cooldowns().isReady(dispatchCooldown()));
    }

    @Test
    void dispatchFacingUnsafeCancelledAndImmobilizedFailuresDoNotConsumeCooldown() {
        enemy.setRotation(180.0F, 0.0F);
        useDispatch();
        assertEquals(-5.0D, vampirePlayer.getLocation().getZ(), 1.0E-9D);
        assertTrue(framework.cooldowns().isReady(dispatchCooldown()));

        enemy.setRotation(0.0F, 0.0F);
        safeLanding.set(false);
        useDispatch();
        assertTrue(framework.cooldowns().isReady(dispatchCooldown()));

        safeLanding.set(true);
        immobilized.add(vampirePlayer.getUniqueId());
        useDispatch();
        assertTrue(framework.cooldowns().isReady(dispatchCooldown()));
        immobilized.clear();

        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onTeleport(PlayerTeleportEvent event) {
                if (event.getPlayer().equals(vampirePlayer)) {
                    event.setCancelled(true);
                }
            }
        }, plugin);
        useDispatch();
        assertEquals(-5.0D, vampirePlayer.getLocation().getZ(), 1.0E-9D);
        assertTrue(framework.cooldowns().isReady(dispatchCooldown()));
    }

    @Test
    void deathSpawnsNamedBatForExactlyEightSecondsAndClosesSense() {
        useBloodSense();
        callDeath(vampirePlayer, enemy, melee(enemy, vampirePlayer, 20.0D));

        Bat bat = activeBats().getFirst();
        assertEquals(Component.text(vampirePlayer.getName()), bat.customName());
        assertTrue(bat.isCustomNameVisible());
        assertFalse(bat.isPersistent());
        assertTrue(glowing.wasRestored(enemy));

        server.getScheduler().performTicks(159L);
        assertTrue(bat.isValid());
        server.getScheduler().performTicks(1L);
        assertFalse(bat.isValid());
    }

    @Test
    void roundEndRemovesBatsAndClearsBothCooldowns() {
        useBloodSense();
        callDeath(vampirePlayer, enemy, melee(enemy, vampirePlayer, 20.0D));
        assertFalse(activeBats().isEmpty());

        framework.endRound();

        assertTrue(activeBats().isEmpty());
        assertTrue(framework.cooldowns().isReady(bloodSenseCooldown()));
        assertTrue(framework.cooldowns().isReady(dispatchCooldown()));
    }

    private PlayerMock addPlayer(String name, double x, double y, double z, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, y, z));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private void activateVampire() {
        framework.players().select(vampirePlayer.getUniqueId(), OfficialClassIds.VAMPIRE);
        framework.players().activateSelected(vampirePlayer.getUniqueId());
        framework.loadouts().apply(vampirePlayer, vampire.loadout(), Map.of(), Color.RED);
    }

    private PlayerInteractEvent useBloodSense() {
        return interact(vampirePlayer.getInventory().getItem(5));
    }

    private PlayerInteractEvent useDispatch() {
        return interact(vampirePlayer.getInventory().getItem(6));
    }

    private PlayerInteractEvent interact(ItemStack item) {
        PlayerInteractEvent event = new PlayerInteractEvent(
                vampirePlayer,
                Action.RIGHT_CLICK_AIR,
                item,
                null,
                BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private List<Bat> activeBats() {
        return world.getEntities().stream()
                .filter(Bat.class::isInstance)
                .map(Bat.class::cast)
                .filter(Bat::isValid)
                .toList();
    }

    @SuppressWarnings("removal")
    private void callDeath(
            PlayerMock victim,
            PlayerMock killer,
            EntityDamageByEntityEvent lastDamage
    ) {
        victim.setKiller(killer);
        victim.setLastDamageCause(lastDamage);
        server.getPluginManager().callEvent(new PlayerDeathEvent(
                victim,
                lastDamage.getDamageSource(),
                new ArrayList<>(),
                0,
                Component.empty(),
                false));
    }

    private static EntityDamageByEntityEvent melee(
            Player attacker,
            Player target,
            double amount
    ) {
        return damage(attacker, target, EntityDamageEvent.DamageCause.ENTITY_ATTACK, amount);
    }

    @SuppressWarnings("removal")
    private static EntityDamageByEntityEvent damage(
            Player attacker,
            Player target,
            EntityDamageEvent.DamageCause cause,
            double amount
    ) {
        return new EntityDamageByEntityEvent(
                attacker,
                target,
                cause,
                DamageSource.builder(DamageType.PLAYER_ATTACK)
                        .withCausingEntity(attacker)
                        .withDirectEntity(attacker)
                        .build(),
                amount);
    }

    private CooldownKey bloodSenseCooldown() {
        return new CooldownKey(
                OfficialClassIds.VAMPIRE,
                "blood_sense",
                CooldownScope.PLAYER,
                vampirePlayer.getUniqueId().toString());
    }

    private CooldownKey dispatchCooldown() {
        return new CooldownKey(
                OfficialClassIds.VAMPIRE,
                "insidious_dispatch",
                CooldownScope.PLAYER,
                vampirePlayer.getUniqueId().toString());
    }

    private static final class RecordingGlowingPresenter
            implements PrivateGlowingSession.Presenter {
        private final List<Presentation> shown = new ArrayList<>();
        private final List<Presentation> restored = new ArrayList<>();

        @Override
        public void show(Player viewer, LivingEntity target, int durationTicks) {
            shown.add(new Presentation(viewer.getUniqueId(), target.getUniqueId(), durationTicks));
        }

        @Override
        public void restore(Player viewer, LivingEntity target) {
            restored.add(new Presentation(viewer.getUniqueId(), target.getUniqueId(), 0));
        }

        private boolean wasShown(Player viewer, LivingEntity target, int durationTicks) {
            return shown.contains(new Presentation(
                    viewer.getUniqueId(), target.getUniqueId(), durationTicks));
        }

        private boolean wasShownTo(LivingEntity target) {
            return shown.stream().anyMatch(entry -> entry.targetId().equals(target.getUniqueId()));
        }

        private boolean wasRestored(LivingEntity target) {
            return restored.stream().anyMatch(
                    entry -> entry.targetId().equals(target.getUniqueId()));
        }
    }

    private record Presentation(UUID viewerId, UUID targetId, int durationTicks) {
    }
}
