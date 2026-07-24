package me.jadehypixel.annihilation.classes.impl.ninja;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.combat.DamageKind;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.support.RecordingCombatService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Snowball;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.ProjectileHitEvent;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NinjaBukkitTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock ninjaPlayer;
    private PlayerMock ally;
    private PlayerMock enemy;
    private NinjaClass ninja;
    private ClassFramework framework;
    private RecordingCombatService combat;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        plugin.getConfig().set("classes.ninja.ascension.toggle-lock-seconds", 0);
        world = server.addSimpleWorld("world");
        ninjaPlayer = addPlayer("NinjaTester", 0.0D, 65.0D, 0.0D, TeamId.RED);
        ally = addPlayer("AllyTester", 2.0D, 65.0D, 0.0D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 3.0D, 65.0D, 0.0D, TeamId.BLUE);
        ninjaPlayer.setRotation(0.0F, 0.0F);

        ninja = new NinjaClass((caster, velocity) -> {
            Snowball projectile = world.spawn(caster.getEyeLocation(), Snowball.class);
            projectile.setShooter(caster);
            projectile.setVelocity(velocity);
            return projectile;
        });
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(ninja);
        registry.freeze();
        combat = new RecordingCombatService();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000, Set.of(OfficialClassIds.NINJA), Set.of(), false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)),
                combat);
        framework.players().select(ninjaPlayer.getUniqueId(), OfficialClassIds.NINJA);
        framework.players().activateSelected(ninjaPlayer.getUniqueId());
        framework.loadouts().apply(ninjaPlayer, ninja.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesExactStarterItemsAndSilentSteps() {
        assertEquals(Material.GOLDEN_SWORD, ninjaPlayer.getInventory().getItem(0).getType());
        assertNull(ninjaPlayer.getInventory().getItem(6));
        assertEquals(Material.FIREWORK_STAR, ninjaPlayer.getInventory().getItem(3).getType());
        ItemStack shuriken = ninjaPlayer.getInventory().getItem(4);
        assertEquals(Material.PRISMARINE_CRYSTALS, shuriken.getType());
        assertEquals(4, shuriken.getAmount());
        assertEquals(NinjaClass.SHURIKEN,
                framework.itemTagger().identify(shuriken).orElseThrow());
        assertEquals(Material.RABBIT_FOOT, ninjaPlayer.getInventory().getItem(5).getType());
        assertTrue(ninjaPlayer.isSilent());
    }

    @Test
    void physicalVolleyConsumesOneLaunchesThreeAndReturnsOneAfterFifteenSeconds() {
        PlayerInteractEvent interaction = interact(4, Action.RIGHT_CLICK_AIR);

        assertEquals(Event.Result.DENY, interaction.useItemInHand());
        assertEquals(3, ninjaPlayer.getInventory().getItem(4).getAmount());
        assertEquals(3, ninja.trackedShurikenCount());
        assertEquals(1, ninja.pendingShurikenReturnCount(ninjaPlayer.getUniqueId()));
        assertEquals(3, world.getEntitiesByClass(Snowball.class).size());
        assertTrue(world.getEntitiesByClass(Snowball.class).stream()
                .allMatch(projectile -> projectile.getItem().getType()
                        == Material.PRISMARINE_CRYSTALS));

        server.getScheduler().performTicks(299L);
        assertEquals(3, ninjaPlayer.getInventory().getItem(4).getAmount());
        server.getScheduler().performTicks(1L);
        assertEquals(4, ninjaPlayer.getInventory().getItem(4).getAmount());
        assertEquals(0, ninja.pendingShurikenReturnCount(ninjaPlayer.getUniqueId()));
    }

    @Test
    void theFourthShurikenIsAReservedControllerAndCannotBeConsumed() {
        ninjaPlayer.getInventory().getItem(4).setAmount(1);

        interact(4, Action.RIGHT_CLICK_AIR);

        assertEquals(1, ninjaPlayer.getInventory().getItem(4).getAmount());
        assertEquals(0, ninja.trackedShurikenCount());
        assertEquals(0, ninja.pendingShurikenReturnCount(ninjaPlayer.getUniqueId()));
    }

    @Test
    void physicalShurikenDealsFixedTrueDamageRevealsAndKnocksBack() {
        enemy.getInventory().setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));
        enemy.addPotionEffect(new PotionEffect(
                PotionEffectType.INVISIBILITY, 200, 0, false, false, true));
        interact(4, Action.RIGHT_CLICK_AIR);
        Snowball projectile = shurikenProjectiles().getFirst();

        hit(projectile, enemy);

        assertEquals(1, combat.hits().size());
        assertEquals(1.0D, combat.hits().getFirst().damage().amount());
        assertEquals(DamageKind.TRUE, combat.hits().getFirst().damage().kind());
        assertTrue(combat.hits().getFirst().damage().awardsKillCredit());
        assertFalse(enemy.hasPotionEffect(PotionEffectType.INVISIBILITY));
        assertTrue(enemy.getVelocity().lengthSquared() > 0.0D);
        assertEquals(2, ninja.trackedShurikenCount());
        assertEquals(0, enemy.getNoDamageTicks());
    }

    @Test
    void allThreeMagicShurikensCanHitAndTheirRandomEffectsStackByDuration() {
        interact(4, Action.LEFT_CLICK_AIR);

        for (Snowball projectile : List.copyOf(shurikenProjectiles())) {
            hit(projectile, enemy);
        }

        assertEquals(3, combat.hits().size());
        assertTrue(combat.hits().stream()
                .allMatch(hit -> hit.damage().kind() == DamageKind.TRUE
                        && hit.damage().amount() == 1.0D));
        PotionEffect slowness = enemy.getPotionEffect(PotionEffectType.SLOWNESS);
        PotionEffect poison = enemy.getPotionEffect(PotionEffectType.POISON);
        int representedHits = (slowness == null ? 0 : slowness.getDuration() / 60)
                + (poison == null ? 0 : poison.getDuration() / 40);
        assertEquals(3, representedHits);
        assertEquals(0, ninja.trackedShurikenCount());
    }

    @Test
    void instantSmokeAffectsEnemiesAndAlliesWithoutOverwritingLongerSpeed() {
        ally.addPotionEffect(new PotionEffect(
                PotionEffectType.SPEED,
                PotionEffect.INFINITE_DURATION,
                1,
                false,
                true,
                true));

        interact(3, Action.LEFT_CLICK_AIR);
        server.getScheduler().performTicks(1L);

        assertEquals(1, ninja.activeSmokeFieldCount());
        assertEquals(1, ninjaPlayer.getPotionEffect(PotionEffectType.SPEED).getAmplifier());
        assertTrue(ally.getPotionEffect(PotionEffectType.SPEED).isInfinite());
        assertEquals(1, enemy.getPotionEffect(PotionEffectType.BLINDNESS).getAmplifier());
        assertEquals(1, enemy.getPotionEffect(PotionEffectType.SLOWNESS).getAmplifier());

        server.getScheduler().performTicks(80L);
        assertEquals(0, ninja.activeSmokeFieldCount());
        assertTrue(ally.getPotionEffect(PotionEffectType.SPEED).isInfinite());
    }

    @Test
    void thrownSmokeUsesThePublishedTwoSecondFuse() {
        interact(3, Action.RIGHT_CLICK_AIR);

        assertEquals(1, ninja.thrownSmokeBombCount());
        assertEquals(0, ninja.activeSmokeFieldCount());
        assertEquals(Material.FIREWORK_STAR,
                world.getEntitiesByClass(Snowball.class).iterator().next().getItem().getType());
        server.getScheduler().performTicks(39L);
        assertEquals(1, ninja.thrownSmokeBombCount());
        server.getScheduler().performTicks(1L);
        assertEquals(0, ninja.thrownSmokeBombCount());
        assertEquals(1, ninja.activeSmokeFieldCount());
    }

    @Test
    void ascensionTogglesPermanentJumpBoostTwoAndRestoresCleanly() {
        interact(5, Action.RIGHT_CLICK_AIR);

        PotionEffect jump = ninjaPlayer.getPotionEffect(PotionEffectType.JUMP_BOOST);
        assertNotNull(jump);
        assertTrue(jump.isInfinite());
        assertEquals(1, jump.getAmplifier());
        assertTrue(ninja.isAscensionEnabled(ninjaPlayer.getUniqueId()));

        interact(5, Action.RIGHT_CLICK_AIR);

        assertFalse(ninja.isAscensionEnabled(ninjaPlayer.getUniqueId()));
        assertFalse(ninjaPlayer.hasPotionEffect(PotionEffectType.JUMP_BOOST));
    }

    @Test
    void classExitRestoresSoundAndCancelsOwnedAscensionAndShurikenWork() {
        interact(5, Action.RIGHT_CLICK_AIR);
        interact(4, Action.RIGHT_CLICK_AIR);

        framework.players().activate(ninjaPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);

        assertFalse(ninjaPlayer.isSilent());
        assertFalse(ninjaPlayer.hasPotionEffect(PotionEffectType.JUMP_BOOST));
        assertEquals(0, ninja.trackedShurikenCount());
        assertEquals(0, ninja.pendingShurikenReturnCount(ninjaPlayer.getUniqueId()));
    }

    @Test
    void roundCleanupRemovesSmokeAndRestoresSilentState() {
        interact(3, Action.LEFT_CLICK_AIR);
        server.getScheduler().performTicks(1L);
        assertEquals(1, ninja.activeSmokeFieldCount());

        framework.endRound();

        assertEquals(0, ninja.activeSmokeFieldCount());
        assertEquals(0, ninja.thrownSmokeBombCount());
        assertFalse(ninjaPlayer.isSilent());
    }

    private PlayerMock addPlayer(String name, double x, double y, double z, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, y, z));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private PlayerInteractEvent interact(int slot, Action action) {
        ninjaPlayer.getInventory().setHeldItemSlot(slot);
        PlayerInteractEvent event = new PlayerInteractEvent(
                ninjaPlayer,
                action,
                ninjaPlayer.getInventory().getItemInMainHand(),
                null,
                BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private List<Snowball> shurikenProjectiles() {
        return world.getEntitiesByClass(Snowball.class).stream()
                .filter(projectile -> projectile.getItem().getType()
                        == Material.PRISMARINE_CRYSTALS)
                .toList();
    }

    private void hit(Snowball projectile, PlayerMock target) {
        server.getPluginManager().callEvent(
                new ProjectileHitEvent(projectile, target, null, null));
    }
}
