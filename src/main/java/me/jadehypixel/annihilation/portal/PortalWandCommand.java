package me.jadehypixel.annihilation.portal;

import me.jadehypixel.annihilation.boss.BossSystemSettings;
import me.jadehypixel.annihilation.map.setup.MapSetupTargetProvider;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/** PDC-authenticated map feature wands and boss-world anchor commands. */
public final class PortalWandCommand implements TabExecutor, Listener {
    public static final String PORTAL_PERMISSION = "annihilation.admin.portalwand";
    public static final String BOSS_PERMISSION = "annihilation.admin.boss";
    private static final int MAX_PORTAL_BLOCKS = 128;
    private static final List<BlockFace> FACES = List.of(
            BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH,
            BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST);

    private final MapFeatureStore store;
    private final java.nio.file.Path dataRoot;
    private final String activeMapWorld;
    private final MapSetupTargetProvider additionalTargets;
    private BossSystemSettings settings;
    private final Consumer<MapFeatureStore.Snapshot> reloaded;
    private final NamespacedKey wandKey;
    private final NamespacedKey modeKey;
    private final NamespacedKey valueKey;

    public PortalWandCommand(
            Plugin plugin,
            MapFeatureStore store,
            String activeMapWorld,
            BossSystemSettings settings,
            Consumer<MapFeatureStore.Snapshot> reloaded
    ) {
        this(
                plugin,
                store,
                activeMapWorld,
                settings,
                reloaded,
                MapSetupTargetProvider.none());
    }

    public PortalWandCommand(
            Plugin plugin,
            MapFeatureStore store,
            String activeMapWorld,
            BossSystemSettings settings,
            Consumer<MapFeatureStore.Snapshot> reloaded,
            MapSetupTargetProvider additionalTargets
    ) {
        Plugin checkedPlugin = Objects.requireNonNull(plugin, "plugin");
        this.store = Objects.requireNonNull(store, "store");
        this.dataRoot = checkedPlugin.getDataFolder().toPath()
                .toAbsolutePath()
                .normalize();
        this.activeMapWorld = Objects.requireNonNull(
                activeMapWorld, "activeMapWorld");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.reloaded = Objects.requireNonNull(reloaded, "reloaded");
        this.additionalTargets = Objects.requireNonNull(
                additionalTargets, "additionalTargets");
        this.wandKey = new NamespacedKey(checkedPlugin, "portal_wand");
        this.modeKey = new NamespacedKey(checkedPlugin, "portal_wand_mode");
        this.valueKey = new NamespacedKey(checkedPlugin, "portal_wand_value");
    }

    public void replaceSettings(BossSystemSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players can use map wands.",
                    NamedTextColor.RED));
            return true;
        }
        if (command.getName().equalsIgnoreCase("portalwand")) {
            return classWand(player, args);
        }
        return bossWand(player, args);
    }

    private boolean classWand(Player player, String[] args) {
        if (!player.hasPermission(PORTAL_PERMISSION)) {
            deny(player);
            return true;
        }
        if (args.length != 2 || !args[0].equalsIgnoreCase("class")) {
            player.sendMessage(Component.text(
                    "Use /portalwand class <team>.", NamedTextColor.YELLOW));
            return true;
        }
        TeamId team;
        try {
            team = TeamId.valueOf(args[1].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            player.sendMessage(Component.text("Unknown team.", NamedTextColor.RED));
            return true;
        }
        give(player, "class", team.name(), Material.BLAZE_ROD,
                "Class Portal Wand: " + team.name());
        return true;
    }

    private boolean bossWand(Player player, String[] args) {
        if (!player.hasPermission(BOSS_PERMISSION)) {
            deny(player);
            return true;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("portal")) {
            String id = args[1].toLowerCase(Locale.ROOT);
            if (!id.matches("[a-z0-9_-]+")) {
                player.sendMessage(Component.text("Invalid portal ID.", NamedTextColor.RED));
                return true;
            }
            give(player, "boss_portal", id, Material.END_ROD,
                    "Boss Portal Wand: " + id);
            return true;
        }
        if (args.length == 1) {
            MapFeatureStore.BossWorldPosition type = switch (
                    args[0].toLowerCase(Locale.ROOT)) {
                case "bossspawn" -> MapFeatureStore.BossWorldPosition.BOSS_SPAWN;
                case "playerspawn" -> MapFeatureStore.BossWorldPosition.PLAYER_SPAWN;
                case "spectatorspawn" -> MapFeatureStore.BossWorldPosition.SPECTATOR_SPAWN;
                case "arena-pos1" -> MapFeatureStore.BossWorldPosition.ARENA_MINIMUM;
                case "arena-pos2" -> MapFeatureStore.BossWorldPosition.ARENA_MAXIMUM;
                default -> null;
            };
            if (type != null) {
                try {
                    store.saveBossWorldPosition(settings.worldName(), type, player.getLocation());
                    reload();
                    player.sendMessage(Component.text(
                            "Saved " + args[0] + " in the active map.",
                            NamedTextColor.GREEN));
                } catch (RuntimeException exception) {
                    player.sendMessage(Component.text(exception.getMessage(),
                            NamedTextColor.RED));
                }
                return true;
            }
        }
        player.sendMessage(Component.text(
                "Use /bosswand portal <id> or /bosswand "
                        + "<bossspawn|playerspawn|spectatorspawn|arena-pos1|arena-pos2>.",
                NamedTextColor.YELLOW));
        return true;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null || !item.hasItemMeta()
                || !item.getItemMeta().getPersistentDataContainer()
                .has(wandKey, PersistentDataType.BYTE)) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        ItemMeta meta = item.getItemMeta();
        String mode = meta.getPersistentDataContainer().get(modeKey, PersistentDataType.STRING);
        String value = meta.getPersistentDataContainer().get(valueKey, PersistentDataType.STRING);
        try {
            if ("class".equals(mode)) {
                if (!player.hasPermission(PORTAL_PERMISSION)) {
                    deny(player);
                    return;
                }
                Block clicked = event.getClickedBlock();
                FeatureEditTarget target = editTarget(clicked);
                if (clicked.getType() != Material.NETHER_PORTAL) {
                    throw new IllegalArgumentException("Click a Nether Portal block.");
                }
                BlockBox bounds = connectedPortal(clicked);
                target.store().saveClassPortal(TeamId.valueOf(value), bounds);
                finishEdit(target);
                player.sendMessage(Component.text(
                        "Saved " + value.toLowerCase(Locale.ROOT)
                                + " class portal (" + volume(bounds) + " blocks) for "
                                + target.displayName() + ".",
                        NamedTextColor.GREEN));
            } else if ("boss_portal".equals(mode)) {
                if (!player.hasPermission(BOSS_PERMISSION)) {
                    deny(player);
                    return;
                }
                Block clicked = event.getClickedBlock();
                FeatureEditTarget target = editTarget(clicked);
                Block center = detectBossPortalCenter(clicked);
                target.store().saveBossPortal(new BossPortalAnchor(
                        value,
                        center.getWorld().getName(),
                        center.getX(), center.getY(), center.getZ()));
                finishEdit(target);
                player.sendMessage(Component.text(
                        "Saved 3x3 boss portal '" + value + "' for "
                                + target.displayName() + ".",
                        NamedTextColor.GREEN));
            }
        } catch (RuntimeException exception) {
            String message = exception.getMessage();
            player.sendMessage(Component.text(
                    message == null ? "Invalid portal wand data." : message,
                    NamedTextColor.RED));
        }
    }

    static Block detectBossPortalCenter(Block clicked) {
        List<Block> candidates = new ArrayList<>();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                Block candidate = clicked.getRelative(x, 0, z);
                if (missingFrames(candidate).isEmpty()) {
                    candidates.add(candidate);
                }
            }
        }
        if (candidates.size() == 1) {
            return candidates.getFirst();
        }
        if (candidates.size() > 1) {
            throw new IllegalArgumentException(
                    "Multiple boss portal rings touch that block. Click inside only one ring.");
        }
        List<String> missing = missingFrames(clicked);
        throw new IllegalArgumentException(
                "Boss portal ring is invalid. Build a 5x5 End Portal Frame ring "
                        + "around a 3x3 interior. Missing frame at "
                        + String.join(", ", missing));
    }

    public static List<String> missingFrames(Block center) {
        List<String> missing = new ArrayList<>();
        for (int offset = -1; offset <= 1; offset++) {
            requireFrame(center, offset, 0, -2, missing);
            requireFrame(center, offset, 0, 2, missing);
            requireFrame(center, -2, 0, offset, missing);
            requireFrame(center, 2, 0, offset, missing);
        }
        return List.copyOf(missing);
    }

    private static void requireFrame(
            Block center,
            int x,
            int y,
            int z,
            List<String> missing
    ) {
        Block block = center.getRelative(x, y, z);
        if (block.getType() != Material.END_PORTAL_FRAME) {
            missing.add(block.getX() + "," + block.getY() + "," + block.getZ());
        }
    }

    private static BlockBox connectedPortal(Block origin) {
        ArrayDeque<Block> pending = new ArrayDeque<>();
        Set<String> visited = new HashSet<>();
        List<Block> blocks = new ArrayList<>();
        pending.add(origin);
        while (!pending.isEmpty()) {
            Block block = pending.removeFirst();
            String key = block.getX() + ":" + block.getY() + ":" + block.getZ();
            if (!visited.add(key) || block.getType() != Material.NETHER_PORTAL) {
                continue;
            }
            blocks.add(block);
            if (blocks.size() > MAX_PORTAL_BLOCKS) {
                throw new IllegalArgumentException("Connected portal exceeds "
                        + MAX_PORTAL_BLOCKS + " blocks.");
            }
            FACES.forEach(face -> pending.add(block.getRelative(face)));
        }
        int minX = blocks.stream().mapToInt(Block::getX).min().orElseThrow();
        int maxX = blocks.stream().mapToInt(Block::getX).max().orElseThrow();
        int minY = blocks.stream().mapToInt(Block::getY).min().orElseThrow();
        int maxY = blocks.stream().mapToInt(Block::getY).max().orElseThrow();
        int minZ = blocks.stream().mapToInt(Block::getZ).min().orElseThrow();
        int maxZ = blocks.stream().mapToInt(Block::getZ).max().orElseThrow();
        return new BlockBox(origin.getWorld().getName(),
                minX, maxX, minY, maxY, minZ, maxZ);
    }

    private void give(
            Player player,
            String mode,
            String value,
            Material material,
            String name
    ) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, NamedTextColor.GOLD));
        meta.lore(List.of(Component.text(
                "Right-click the target block to persist it.", NamedTextColor.GRAY)));
        meta.getPersistentDataContainer().set(wandKey, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(modeKey, PersistentDataType.STRING, mode);
        meta.getPersistentDataContainer().set(valueKey, PersistentDataType.STRING, value);
        item.setItemMeta(meta);
        player.getInventory().addItem(item).values().forEach(overflow ->
                player.getWorld().dropItemNaturally(player.getLocation(), overflow));
        player.sendMessage(Component.text("Portal wand added.", NamedTextColor.GREEN));
    }

    private void reload() {
        reloaded.accept(store.load(settings.worldName()));
    }

    private FeatureEditTarget editTarget(Block block) {
        if (block.getWorld().getName().equals(activeMapWorld)) {
            return new FeatureEditTarget(store, null, "the active map");
        }
        Optional<MapSetupTargetProvider.Target> target =
                additionalTargets.target(block.getWorld());
        if (target.isEmpty()) {
            throw new IllegalArgumentException(
                    "Configure portals in active arena world '" + activeMapWorld
                            + "' or inside a map workshop.");
        }
        MapSetupTargetProvider.Target workshop = target.orElseThrow();
        return new FeatureEditTarget(
                new MapFeatureStore(
                        dataRoot,
                        workshop.relativeMapFile(),
                        workshop.id()),
                workshop,
                workshop.displayName());
    }

    private void finishEdit(FeatureEditTarget target) {
        if (target.workshop() == null) {
            reload();
            return;
        }
        additionalTargets.afterAnchorSaved(target.workshop());
    }

    private static int volume(BlockBox box) {
        return (box.maximumX() - box.minimumX() + 1)
                * (box.maximumY() - box.minimumY() + 1)
                * (box.maximumZ() - box.minimumZ() + 1);
    }

    private static void deny(Player player) {
        player.sendMessage(Component.text("You do not have permission.", NamedTextColor.RED));
    }

    private record FeatureEditTarget(
            MapFeatureStore store,
            MapSetupTargetProvider.Target workshop,
            String displayName
    ) {
        private FeatureEditTarget {
            Objects.requireNonNull(store, "store");
            Objects.requireNonNull(displayName, "displayName");
        }
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (command.getName().equalsIgnoreCase("portalwand")) {
            if (args.length == 1) {
                return List.of("class");
            }
            if (args.length == 2) {
                return java.util.Arrays.stream(TeamId.values())
                        .map(team -> team.name().toLowerCase(Locale.ROOT)).toList();
            }
            return List.of();
        }
        if (args.length == 1) {
            return List.of("portal", "bossspawn", "playerspawn", "spectatorspawn",
                    "arena-pos1", "arena-pos2");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("portal")) {
            return List.of("central");
        }
        return List.of();
    }
}
