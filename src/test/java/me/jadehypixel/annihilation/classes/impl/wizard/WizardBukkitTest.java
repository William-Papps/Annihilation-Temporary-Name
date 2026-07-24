package me.jadehypixel.annihilation.classes.impl.wizard;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.DamageKind;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WizardBukkitTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock wizardPlayer;
    private PlayerMock enemy;
    private PlayerMock ally;
    private PlayerMock farEnemy;
    private WizardClass wizard;
    private ClassFramework framework;
    private final AtomicReference<Location> impact = new AtomicReference<>();
    private final AtomicReference<ClassDamage> lastArcaneDamage = new AtomicReference<>();
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        plugin.getConfig().set("classes.wizard.global-cooldown-seconds", 0.0D);
        plugin.getConfig().set("classes.wizard.spells.inferno.cooldown-seconds", 0.0D);
        plugin.getConfig().set("classes.wizard.spells.void-bolt.cooldown-seconds", 0.0D);
        plugin.getConfig().set("classes.wizard.spells.arcane-bolt.cooldown-seconds", 0.0D);
        plugin.getConfig().set("classes.wizard.spells.glacial-nova.cooldown-seconds", 0.0D);
        plugin.getConfig().set("classes.wizard.spells.whirlwind.cooldown-seconds", 0.0D);
        world = server.addSimpleWorld("world");
        wizardPlayer = addPlayer("WizardTester", 0.0D, 0.0D, TeamId.RED);
        enemy = addPlayer("WizardEnemy", 5.0D, 0.0D, TeamId.BLUE);
        ally = addPlayer("WizardAlly", 5.5D, 0.0D, TeamId.RED);
        farEnemy = addPlayer("WizardFarEnemy", 7.0D, 0.0D, TeamId.BLUE);
        impact.set(enemy.getLocation());
        wizard = new WizardClass(
                (player, range) -> Optional.of(impact.get().clone()),
                new WizardSpellImmunityTracker(),
                (environment, caster, target, damage) -> {
                    lastArcaneDamage.set(damage);
                    target.setHealth(Math.max(0.0D, target.getHealth() - damage.amount()));
                });
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(wizard);
        registry.freeze();
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        0, Set.of(OfficialClassIds.WIZARD), Set.of(), false),
                NexusTargetProvider.empty(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                NexusHealthService.empty());
        framework.players().select(wizardPlayer.getUniqueId(), OfficialClassIds.WIZARD);
        framework.players().activateSelected(wizardPlayer.getUniqueId());
        framework.loadouts().apply(wizardPlayer, wizard.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesWandBookWoodenToolsAndCommonEquipment() {
        assertEquals(Material.STICK, wizardPlayer.getInventory().getItem(0).getType());
        assertEquals(Material.ENCHANTED_BOOK, wizardPlayer.getInventory().getItem(1).getType());
        assertEquals(Material.WOODEN_SWORD, wizardPlayer.getInventory().getItem(2).getType());
        assertEquals(Material.WOODEN_PICKAXE, wizardPlayer.getInventory().getItem(3).getType());
        assertEquals(Material.WOODEN_AXE, wizardPlayer.getInventory().getItem(4).getType());
        assertEquals(Material.WOODEN_SHOVEL, wizardPlayer.getInventory().getItem(5).getType());
        assertEquals(WizardClass.WAND, framework.itemTagger().identify(
                wizardPlayer.getInventory().getItem(0)).orElseThrow());
        assertEquals(WizardClass.SPELLBOOK, framework.itemTagger().identify(
                wizardPlayer.getInventory().getItem(1)).orElseThrow());
        assertEquals(Material.AIR, wizardPlayer.getInventory().getItemInOffHand().getType());
    }

    @Test
    void wandCyclesAndSpellbookMenuSelectsWithoutCasting() {
        clickWand(Action.LEFT_CLICK_AIR);
        assertEquals(WizardSpell.VOID_BOLT, wizard.selectedSpell(wizardPlayer.getUniqueId()));
        assertEquals(0, framework.cooldowns().activeCount());

        clickSpellbook();
        assertInstanceOf(WizardSpellMenuHolder.class,
                wizardPlayer.getOpenInventory().getTopInventory().getHolder());
        InventoryClickEvent click = new InventoryClickEvent(
                wizardPlayer.getOpenInventory(),
                InventoryType.SlotType.CONTAINER,
                WizardSpell.ARCANE_BOLT.menuSlot(),
                ClickType.LEFT,
                InventoryAction.PICKUP_ALL);
        server.getPluginManager().callEvent(click);

        assertTrue(click.isCancelled());
        assertEquals(WizardSpell.ARCANE_BOLT,
                wizard.selectedSpell(wizardPlayer.getUniqueId()));
    }

    @Test
    void arcaneBoltDealsArmorReducibleMeleeCreditedAoeOncePerImmunityWindow() {
        cycleTo(WizardSpell.ARCANE_BOLT);
        castWand();

        assertEquals(13.0D, enemy.getHealth());
        assertEquals(20.0D, ally.getHealth());
        assertEquals(20.0D, farEnemy.getHealth());
        assertEquals(1, wizard.immunityCount());
        assertEquals(DamageKind.PHYSICAL, lastArcaneDamage.get().kind());
        assertTrue(lastArcaneDamage.get().awardsKillCredit());
        assertFalse(lastArcaneDamage.get().canCritical());
        assertFalse(lastArcaneDamage.get().inheritsStrength());

        enemy.setNoDamageTicks(0);
        castWand();
        assertEquals(13.0D, enemy.getHealth());
        assertEquals(1, wizard.immunityCount());
    }

    @Test
    void infernoBurnsEnemiesAndOwnsOnlyTemporaryAirFire() {
        world.getBlockAt(5, 63, 0).setType(Material.STONE);
        castWand();

        assertTrue(enemy.getFireTicks() >= 200);
        assertTrue(ally.getFireTicks() <= 0);
        assertEquals(Material.FIRE, world.getBlockAt(5, 64, 0).getType());
        assertEquals(1, wizard.fireBlockCount());
        assertEquals(wizardPlayer.getUniqueId(),
                framework.fires().ownerOf(enemy.getUniqueId()).orElseThrow());

        server.getScheduler().performTicks(200L);
        assertEquals(Material.AIR, world.getBlockAt(5, 64, 0).getType());
        assertEquals(0, wizard.fireBlockCount());
    }

    @Test
    void infernoNeverReplacesAPlayerBlockPlacedOverTrackedFire() {
        world.getBlockAt(5, 63, 0).setType(Material.STONE);
        castWand();
        assertEquals(Material.FIRE, world.getBlockAt(5, 64, 0).getType());

        world.getBlockAt(5, 64, 0).setType(Material.COBBLESTONE);
        farEnemy.teleport(enemy.getLocation());
        castWand();

        assertEquals(Material.COBBLESTONE, world.getBlockAt(5, 64, 0).getType());
        assertEquals(0, wizard.fireBlockCount());
        server.getScheduler().performTicks(200L);
        assertEquals(Material.COBBLESTONE, world.getBlockAt(5, 64, 0).getType());
    }

    @Test
    void voidBoltAppliesWitherOneForFiveSeconds() {
        cycleTo(WizardSpell.VOID_BOLT);
        castWand();

        PotionEffect effect = enemy.getPotionEffect(PotionEffectType.WITHER);
        assertNotNull(effect);
        assertEquals(0, effect.getAmplifier());
        assertEquals(100, effect.getDuration());
        assertFalse(ally.hasPotionEffect(PotionEffectType.WITHER));
    }

    @Test
    void glacialNovaAppliesPublishedEffectsWithoutTargetImmunity() {
        cycleTo(WizardSpell.GLACIAL_NOVA);
        castWand();

        PotionEffect slowness = enemy.getPotionEffect(PotionEffectType.SLOWNESS);
        PotionEffect fatigue = enemy.getPotionEffect(PotionEffectType.MINING_FATIGUE);
        assertNotNull(slowness);
        assertNotNull(fatigue);
        assertEquals(2, slowness.getAmplifier());
        assertEquals(0, fatigue.getAmplifier());
        assertEquals(200, slowness.getDuration());
        assertEquals(0, wizard.immunityCount());
    }

    @Test
    void whirlwindLaunchesCasterAndEnemiesButNotAlliesAndGrantsFiveSecondFallSafety() {
        prepareWhirlwindPositions();
        cycleTo(WizardSpell.WHIRLWIND);
        castWand();

        assertTrue(enemy.getVelocity().getZ() < 0.0D);
        assertTrue(wizardPlayer.getVelocity().getZ() > 0.0D);
        assertEquals(new Vector(), ally.getVelocity());
        assertTrue(framework.fallDamageImmunities().isImmune(wizardPlayer.getUniqueId()));

        server.getScheduler().performTicks(100L);
        assertFalse(framework.fallDamageImmunities().isImmune(wizardPlayer.getUniqueId()));
    }

    @Test
    void whirlwindRespectsSharedMovementImmunity() {
        prepareWhirlwindPositions();
        cycleTo(WizardSpell.WHIRLWIND);
        var immunity = framework.movementImmunities().grant(enemy.getUniqueId());
        castWand();

        assertEquals(new Vector(), enemy.getVelocity());
        assertTrue(wizardPlayer.getVelocity().getZ() > 0.0D);
        immunity.close();
    }

    @Test
    void roundEndClosesMenuRestoresFireAndClearsTransientState() {
        world.getBlockAt(5, 63, 0).setType(Material.STONE);
        castWand();
        assertEquals(1, wizard.immunityCount());
        assertEquals(1, wizard.fireBlockCount());
        clickSpellbook();

        framework.endRound();

        assertEquals(0, wizard.immunityCount());
        assertEquals(0, wizard.fireBlockCount());
        assertEquals(Material.AIR, world.getBlockAt(5, 64, 0).getType());
        assertEquals(0, framework.cooldowns().activeCount());
        assertTrue(wizardPlayer.getOpenInventory().getTopInventory() == null
                || wizardPlayer.getOpenInventory().getTopInventory().getType()
                == InventoryType.CRAFTING);
    }

    private PlayerMock addPlayer(String name, double x, double z, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, z));
        player.setVelocity(new Vector());
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private void cycleTo(WizardSpell spell) {
        while (wizard.selectedSpell(wizardPlayer.getUniqueId()) != spell) {
            clickWand(Action.LEFT_CLICK_AIR);
        }
    }

    private void prepareWhirlwindPositions() {
        wizardPlayer.teleport(new Location(world, 0.0D, 64.0D, 0.0D));
        enemy.teleport(new Location(world, 0.0D, 64.0D, -2.0D));
        ally.teleport(new Location(world, 1.0D, 64.0D, -1.0D));
        farEnemy.teleport(new Location(world, 8.0D, 64.0D, 0.0D));
        wizardPlayer.setVelocity(new Vector());
        enemy.setVelocity(new Vector());
        ally.setVelocity(new Vector());
        impact.set(new Location(world, 0.0D, 64.0D, -1.0D));
    }

    private PlayerInteractEvent clickWand(Action action) {
        wizardPlayer.getInventory().setHeldItemSlot(0);
        PlayerInteractEvent event = new PlayerInteractEvent(
                wizardPlayer,
                action,
                wizardPlayer.getInventory().getItemInMainHand(),
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        assertEquals(Event.Result.DENY, event.useItemInHand());
        return event;
    }

    private void castWand() {
        clickWand(Action.RIGHT_CLICK_AIR);
    }

    private void clickSpellbook() {
        wizardPlayer.getInventory().setHeldItemSlot(1);
        PlayerInteractEvent event = new PlayerInteractEvent(
                wizardPlayer,
                Action.RIGHT_CLICK_AIR,
                wizardPlayer.getInventory().getItemInMainHand(),
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        assertEquals(Event.Result.DENY, event.useItemInHand());
    }
}
