package me.jadehypixel.annihilation.classes.impl.dasher;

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
import me.jadehypixel.annihilation.region.RegionService;
import me.jadehypixel.annihilation.visibility.PrivateBlockPreview;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.PluginDescriptionFile;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DasherBukkitTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock player;
    private DasherClass dasher;
    private ClassFramework framework;
    private RecordingPreviewPresenter previews;
    private AtomicReference<Block> selectedBlock;
    private final Set<UUID> immobilized = new HashSet<>();
    private final AtomicBoolean insideMap = new AtomicBoolean(true);
    private final AtomicBoolean protectedDestination = new AtomicBoolean(false);
    private final AtomicBoolean cancelTeleports = new AtomicBoolean(false);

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
        world = server.addSimpleWorld("world");
        player = server.addPlayer("DasherTester");
        player.teleport(new Location(world, 0.5D, 64.0D, 0.5D, 37.0F, -12.0F));
        selectedBlock = new AtomicReference<>();
        setTarget(0, 63, 8, Material.STONE);
        previews = new RecordingPreviewPresenter();
        DasherDestinationResolver destinations = DasherDestinationResolver.withHitBlocks(
                (ignored, range) -> Optional.ofNullable(selectedBlock.get()));
        dasher = new DasherClass(destinations, previews);

        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(dasher);
        registry.freeze();
        MovementStatusService statuses = playerId -> immobilized.contains(playerId);
        RegionService regions = new RegionService() {
            @Override
            public boolean isInsidePlayableMap(Location location) {
                return insideMap.get();
            }

            @Override
            public boolean isProtectedFor(UUID playerId, Location location) {
                return protectedDestination.get();
            }
        };
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000,
                        Set.of(OfficialClassIds.DASHER),
                        Set.of(),
                        false),
                NexusTargetProvider.empty(),
                ignored -> Optional.empty(),
                AnnihilationXpService.none(),
                NexusHealthService.empty(),
                statuses,
                regions);
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.HIGHEST)
            public void onTeleport(PlayerTeleportEvent event) {
                if (cancelTeleports.get()
                        && event.getCause() == PlayerTeleportEvent.TeleportCause.PLUGIN) {
                    event.setCancelled(true);
                }
            }
        }, plugin);
        activateDasher();
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTaggedPurpleDyeAndCommonWoodenLoadout() {
        assertEquals(Material.WOODEN_SWORD, player.getInventory().getItem(0).getType());
        assertEquals(Material.WOODEN_PICKAXE, player.getInventory().getItem(1).getType());
        assertEquals(Material.WOODEN_AXE, player.getInventory().getItem(2).getType());
        assertEquals(Material.WOODEN_SHOVEL, player.getInventory().getItem(3).getType());
        ItemStack blink = player.getInventory().getItem(4);
        assertEquals(Material.PURPLE_DYE, blink.getType());
        assertEquals(DasherClass.BLINK, framework.itemTagger().identify(blink).orElseThrow());
        assertEquals(Material.AIR, player.getInventory().getItemInOffHand().getType());
    }

    @Test
    void privatelyPreviewsAllThreeDistanceBandsAndRestoresOnMoveAndClassChange() {
        holdBlinkAndRefresh();
        assertEquals("DasherTester:0,63,8:EMERALD_BLOCK", previews.shown.getLast());

        setTarget(0, 63, 12, Material.STONE);
        server.getScheduler().performTicks(2L);
        assertEquals("DasherTester:0,63,8", previews.restored.getLast());
        assertEquals("DasherTester:0,63,12:GOLD_BLOCK", previews.shown.getLast());

        setTarget(0, 63, 18, Material.STONE);
        server.getScheduler().performTicks(2L);
        assertEquals("DasherTester:0,63,18:DIAMOND_BLOCK", previews.shown.getLast());

        framework.players().activate(player.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertEquals("DasherTester:0,63,18", previews.restored.getLast());
    }

    @Test
    void successfulSneakRightClickTeleportsPreservesViewClearsFallAndStartsDistanceCooldown() {
        holdBlinkAndRefresh();
        player.setSneaking(true);
        player.setFallDistance(13.0F);
        player.setFoodLevel(11);

        PlayerInteractEvent interaction = useBlink();

        assertEquals(Event.Result.DENY, interaction.useItemInHand());
        assertEquals(0.5D, player.getLocation().getX(), 1.0E-9D);
        assertEquals(64.0D, player.getLocation().getY(), 1.0E-9D);
        assertEquals(8.5D, player.getLocation().getZ(), 1.0E-9D);
        assertEquals(37.0F, player.getLocation().getYaw(), 1.0E-6F);
        assertEquals(-12.0F, player.getLocation().getPitch(), 1.0E-6F);
        assertEquals(0.0F, player.getFallDistance(), 0.0F);
        assertEquals(11, player.getFoodLevel());
        assertFalse(player.hasPotionEffect(PotionEffectType.BLINDNESS));
        assertFalse(player.hasPotionEffect(PotionEffectType.WEAKNESS));
        assertFalse(framework.cooldowns().isReady(blinkCooldown()));
        assertEquals("DasherTester:0,63,8", previews.restored.getLast());
    }

    @Test
    void sneakRequirementImmobilizationAndUnsafeTargetsDoNotConsumeCooldown() {
        holdBlinkAndRefresh();
        useBlink();
        assertTrue(framework.cooldowns().isReady(blinkCooldown()));
        assertEquals(0.5D, player.getLocation().getZ(), 1.0E-9D);

        player.setSneaking(true);
        immobilized.add(player.getUniqueId());
        useBlink();
        assertTrue(framework.cooldowns().isReady(blinkCooldown()));
        immobilized.clear();

        setTarget(0, 63, 8, Material.GLASS);
        useBlink();
        assertTrue(framework.cooldowns().isReady(blinkCooldown()));

        setTarget(0, 63, 8, Material.STONE);
        protectedDestination.set(true);
        useBlink();
        assertTrue(framework.cooldowns().isReady(blinkCooldown()));
        protectedDestination.set(false);
        insideMap.set(false);
        useBlink();
        assertTrue(framework.cooldowns().isReady(blinkCooldown()));
    }

    @Test
    void cancelledTeleportDoesNotConsumeCooldownOrMovePlayer() {
        holdBlinkAndRefresh();
        player.setSneaking(true);
        cancelTeleports.set(true);

        useBlink();

        assertEquals(0.5D, player.getLocation().getZ(), 1.0E-9D);
        assertTrue(framework.cooldowns().isReady(blinkCooldown()));
        assertTrue(previews.restored.isEmpty());
    }

    @Test
    void cooldownBlocksASecondValidBlinkAndRoundEndClearsItAndThePreview() {
        holdBlinkAndRefresh();
        player.setSneaking(true);
        useBlink();
        assertFalse(framework.cooldowns().isReady(blinkCooldown()));

        setTarget(0, 63, 16, Material.STONE);
        useBlink();
        assertEquals(8.5D, player.getLocation().getZ(), 1.0E-9D);

        server.getScheduler().performTicks(2L);
        assertFalse(previews.shown.isEmpty());
        framework.endRound();

        assertTrue(framework.cooldowns().isReady(blinkCooldown()));
        assertEquals("DasherTester:0,63,16", previews.restored.getLast());
    }

    private void activateDasher() {
        framework.players().select(player.getUniqueId(), OfficialClassIds.DASHER);
        framework.players().activateSelected(player.getUniqueId());
        framework.loadouts().apply(player, dasher.loadout(), Map.of(), Color.RED);
    }

    private void holdBlinkAndRefresh() {
        player.getInventory().setHeldItemSlot(4);
        server.getScheduler().performTicks(2L);
    }

    private PlayerInteractEvent useBlink() {
        PlayerInteractEvent event = new PlayerInteractEvent(
                player,
                Action.RIGHT_CLICK_AIR,
                player.getInventory().getItem(4),
                null,
                BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private void setTarget(int x, int y, int z, Material material) {
        Block target = world.getBlockAt(x, y, z);
        target.setType(material);
        selectedBlock.set(target);
    }

    private CooldownKey blinkCooldown() {
        return new CooldownKey(
                OfficialClassIds.DASHER,
                "blink",
                CooldownScope.PLAYER,
                player.getUniqueId().toString());
    }

    private static final class RecordingPreviewPresenter
            implements PrivateBlockPreview.Presenter {
        private final List<String> shown = new ArrayList<>();
        private final List<String> restored = new ArrayList<>();

        @Override
        public void show(Player viewer, Location location, Material material) {
            shown.add(viewer.getName() + ":" + coordinates(location) + ":" + material);
        }

        @Override
        public void restore(Player viewer, Location location) {
            restored.add(viewer.getName() + ":" + coordinates(location));
        }

        private static String coordinates(Location location) {
            return location.getBlockX() + "," + location.getBlockY() + "," + location.getBlockZ();
        }
    }
}
