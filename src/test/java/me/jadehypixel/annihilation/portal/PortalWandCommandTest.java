package me.jadehypixel.annihilation.portal;

import me.jadehypixel.annihilation.boss.BossDefinition;
import me.jadehypixel.annihilation.boss.BossSystemSettings;
import me.jadehypixel.annihilation.boss.BossType;
import me.jadehypixel.annihilation.map.GameMapDefinition;
import me.jadehypixel.annihilation.map.setup.MapSetupTargetProvider;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Material;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PortalWandCommandTest {
    private ServerMock server;
    private PluginMock plugin;
    private PlayerMock player;
    private WorldMock activeWorld;
    private WorldMock workshopWorld;
    private WorldMock bossWorld;
    private MapFeatureStore activeStore;
    private MapFeatureStore workshopStore;
    private AtomicInteger activeReloads;
    private AtomicInteger workshopRefreshes;
    private PortalWandCommand command;

    @BeforeEach
    void setUp() throws Exception {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        player = server.addPlayer();
        player.setOp(true);
        activeWorld = server.addSimpleWorld("active_arena");
        workshopWorld = server.addSimpleWorld("annihilation_workshop_portals");
        bossWorld = server.addSimpleWorld("annihilation_boss");

        Path data = plugin.getDataFolder().toPath();
        writeMap(data.resolve("maps/active.yml"), "active", activeWorld.getName());
        writeMap(
                data.resolve("map-workshops/portals/map.yml"),
                "portals",
                workshopWorld.getName());
        activeStore = new MapFeatureStore(data, "maps/active.yml", "active");
        workshopStore = new MapFeatureStore(
                data,
                "map-workshops/portals/map.yml",
                "portals");
        activeReloads = new AtomicInteger();
        workshopRefreshes = new AtomicInteger();
        MapSetupTargetProvider workshops = new MapSetupTargetProvider() {
            @Override
            public Optional<Target> target(org.bukkit.World world) {
                if (world != null && world.getName().equals(workshopWorld.getName())) {
                    return Optional.of(new Target(
                            "portals",
                            "Workshop portals",
                            "map-workshops/portals/map.yml"));
                }
                return Optional.empty();
            }

            @Override
            public Optional<Target> target(String id) {
                if ("portals".equals(id)) {
                    return Optional.of(new Target(
                            "portals",
                            "Workshop portals",
                            "map-workshops/portals/map.yml"));
                }
                return Optional.empty();
            }

            @Override
            public Optional<GameMapDefinition> definition(org.bukkit.World world) {
                return Optional.empty();
            }

            @Override
            public void afterAnchorSaved(Target target) {
                workshopRefreshes.incrementAndGet();
            }
        };
        command = new PortalWandCommand(
                plugin,
                activeStore,
                activeWorld.getName(),
                bossSettings(),
                ignored -> activeReloads.incrementAndGet(),
                workshops);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void savesThreeByThreeBossPortalToWorkshopFromAnyInteriorBlock() {
        Block center = workshopWorld.getBlockAt(10, 64, 10);
        buildFrameRing(center);
        ItemStack wand = giveWand(
                "bosswand", "portal", "central", Material.END_ROD);

        interact(center.getRelative(1, 0, 1), wand);

        BossPortalAnchor saved = workshopStore.load("annihilation_boss")
                .bossPortals()
                .get("central");
        assertEquals(10, saved.x());
        assertEquals(64, saved.y());
        assertEquals(10, saved.z());
        assertEquals(workshopWorld.getName(), saved.worldName());
        assertEquals(1, workshopRefreshes.get());
        assertEquals(0, activeReloads.get());
        assertTrue(activeStore.load("annihilation_boss").bossPortals().isEmpty());
    }

    @Test
    void bossPortalSlotTwoAliasSavesSecondaryPortalToWorkshop() {
        Block center = workshopWorld.getBlockAt(12, 64, 12);
        buildFrameRing(center);
        ItemStack wand = giveWand(
                "bosswand", "portal", "2", Material.END_ROD);

        interact(center, wand);

        BossPortalAnchor saved = workshopStore.load("annihilation_boss")
                .bossPortals()
                .get("secondary");
        assertEquals(12, saved.x());
        assertEquals(64, saved.y());
        assertEquals(12, saved.z());
        assertEquals(workshopWorld.getName(), saved.worldName());
    }

    @Test
    void bossWorldAnchorCanBeSavedIntoNamedWorkshopDraft() {
        player.teleport(new Location(bossWorld, 4.5D, 64.0D, 8.5D, 90.0F, 0.0F));

        assertTrue(command.onCommand(
                player,
                new TestCommand("bosswand"),
                "bosswand",
                new String[]{"playerspawn", "portals"}));

        BossWorldAnchors anchors = workshopStore.load("annihilation_boss").bossWorld();
        assertTrue(anchors.playerSpawn().isPresent());
        assertEquals(4.5D, anchors.playerSpawn().orElseThrow().x());
        assertEquals(8.5D, anchors.playerSpawn().orElseThrow().z());
        assertTrue(activeStore.load("annihilation_boss")
                .bossWorld()
                .playerSpawn()
                .isEmpty());
        assertEquals(1, workshopRefreshes.get());
        assertEquals(0, activeReloads.get());
    }

    @Test
    void savesConnectedTeamClassPortalToWorkshop() {
        for (int y = 64; y <= 66; y++) {
            workshopWorld.getBlockAt(20, y, 20)
                    .setType(Material.NETHER_PORTAL);
            workshopWorld.getBlockAt(21, y, 20)
                    .setType(Material.NETHER_PORTAL);
        }
        ItemStack wand = giveWand(
                "portalwand", "class", "red", Material.BLAZE_ROD);

        interact(workshopWorld.getBlockAt(20, 64, 20), wand);

        BlockBox saved = workshopStore.load("annihilation_boss")
                .classPortals()
                .get(TeamId.RED);
        assertEquals(
                new BlockBox(
                        workshopWorld.getName(),
                        20, 21, 64, 66, 20, 20),
                saved);
        assertEquals(1, workshopRefreshes.get());
        assertEquals(0, activeReloads.get());
        assertTrue(activeStore.load("annihilation_boss").classPortals().isEmpty());
    }

    @Test
    void activeMapEditStillReloadsOnlyActiveRuntimeFeatures() {
        Block center = activeWorld.getBlockAt(30, 70, 30);
        buildFrameRing(center);
        ItemStack wand = giveWand(
                "bosswand", "portal", "central", Material.END_ROD);

        interact(center, wand);

        assertEquals(1, activeReloads.get());
        assertEquals(0, workshopRefreshes.get());
        assertEquals(
                activeWorld.getName(),
                activeStore.load("annihilation_boss")
                        .bossPortals()
                        .get("central")
                        .worldName());
    }

    private ItemStack giveWand(
            String commandName,
            String first,
            String second,
            Material material
    ) {
        player.getInventory().clear();
        assertTrue(command.onCommand(
                player,
                new TestCommand(commandName),
                commandName,
                new String[]{first, second}));
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item != null && item.getType() == material) {
                return item;
            }
        }
        throw new AssertionError("Portal wand was not added");
    }

    private void interact(Block block, ItemStack wand) {
        player.getInventory().setItemInMainHand(wand);
        command.onInteract(new PlayerInteractEvent(
                player,
                Action.RIGHT_CLICK_BLOCK,
                wand,
                block,
                BlockFace.UP,
                EquipmentSlot.HAND));
    }

    private static void buildFrameRing(Block center) {
        for (int offset = -1; offset <= 1; offset++) {
            center.getRelative(offset, 0, -2)
                    .setType(Material.END_PORTAL_FRAME);
            center.getRelative(offset, 0, 2)
                    .setType(Material.END_PORTAL_FRAME);
            center.getRelative(-2, 0, offset)
                    .setType(Material.END_PORTAL_FRAME);
            center.getRelative(2, 0, offset)
                    .setType(Material.END_PORTAL_FRAME);
        }
    }

    private static void writeMap(Path file, String id, String world)
            throws Exception {
        Files.createDirectories(file.getParent());
        Files.writeString(file, """
                config-version: 1
                id: %s
                world:
                  name: %s
                teams:
                  red:
                    spawn: {x: 0, y: 64, z: 0}
                """.formatted(id, world));
    }

    private static BossSystemSettings bossSettings() {
        EnumMap<BossType, BossDefinition> definitions =
                new EnumMap<>(BossType.class);
        for (BossType type : BossType.values()) {
            EntityType entity = type == BossType.THE_WITHER
                    ? EntityType.WITHER
                    : EntityType.IRON_GOLEM;
            definitions.put(
                    type,
                    new BossDefinition(type, true, 1, entity, 100.0D));
        }
        return new BossSystemSettings(
                true,
                4,
                Duration.ofMinutes(10),
                Duration.ofSeconds(30),
                Duration.ofMinutes(3),
                Duration.ofMinutes(3),
                Duration.ofSeconds(1),
                Duration.ofSeconds(5),
                true,
                "annihilation_boss",
                false,
                List.of("central"),
                definitions);
    }

    private static final class TestCommand extends Command {
        private TestCommand(String name) {
            super(name);
        }

        @Override
        public boolean execute(
                CommandSender sender,
                String label,
                String[] arguments
        ) {
            return false;
        }
    }
}
