package me.jadehypixel.annihilation.map.setup;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationManager;
import me.jadehypixel.annihilation.config.ConfigurationReloadResult;
import me.jadehypixel.annihilation.map.GameMapDefinition;
import me.jadehypixel.annihilation.map.MapConfigurationSettings;
import me.jadehypixel.annihilation.map.TeamMapDefinition;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Persistent in-world editor for the active map's team anchors.
 */
public final class MapSetupCommand implements TabExecutor, Listener {
    public static final String PERMISSION = "annihilation.admin.mapsetup";
    private static final String ROOT_USAGE =
            "/annimap <setspawn|setdefender|setrift|nexuswand|protect|status|workshop> [arguments]";
    private static final List<String> SUBCOMMANDS = List.of(
            "setspawn", "setdefender", "setrift", "nexuswand", "protect", "status",
            "workshop");
    private static final List<String> TEAM_NAMES = Arrays.stream(TeamId.values())
            .map(team -> team.name().toLowerCase(Locale.ROOT))
            .toList();
    private static final List<String> SPAWN_SLOTS =
            List.of("1", "2", "3", "4");

    private final ConfigurationManager configurations;
    private final Supplier<MapConfigurationSettings> currentSettings;
    private final Consumer<MapConfigurationSettings> onMapActivated;
    private final MapDefinitionEditor editor;
    private final NamespacedKey nexusWandTeamKey;
    private final NamespacedKey protectionWandKey;
    private final Map<UUID, ProtectionSelection> protectionSelections = new HashMap<>();
    private final MapSetupTargetProvider additionalTargets;
    private final TabExecutor workshopCommands;

    public MapSetupCommand(
            JavaPlugin plugin,
            ConfigurationManager configurations,
            Supplier<MapConfigurationSettings> currentSettings,
            Consumer<MapConfigurationSettings> onMapActivated,
            MapSetupTargetProvider additionalTargets,
            TabExecutor workshopCommands
    ) {
        JavaPlugin checkedPlugin = Objects.requireNonNull(plugin, "plugin");
        this.configurations = Objects.requireNonNull(configurations, "configurations");
        this.currentSettings = Objects.requireNonNull(currentSettings, "currentSettings");
        this.onMapActivated = Objects.requireNonNull(onMapActivated, "onMapActivated");
        this.additionalTargets = Objects.requireNonNull(
                additionalTargets, "additionalTargets");
        this.workshopCommands = workshopCommands;
        editor = new MapDefinitionEditor(checkedPlugin.getDataFolder().toPath());
        nexusWandTeamKey = new NamespacedKey(checkedPlugin, "map_setup_nexus_team");
        protectionWandKey = new NamespacedKey(checkedPlugin, "map_setup_protection_wand");
    }

    public MapSetupCommand(
            JavaPlugin plugin,
            ConfigurationManager configurations,
            Supplier<MapConfigurationSettings> currentSettings,
            Consumer<MapConfigurationSettings> onMapActivated
    ) {
        this(
                plugin,
                configurations,
                currentSettings,
                onMapActivated,
                MapSetupTargetProvider.none(),
                null);
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(Component.text(
                    "You do not have permission to edit maps.", NamedTextColor.RED));
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text(
                    "Map locations must be set by an in-game player.", NamedTextColor.RED));
            return true;
        }

        Optional<Shortcut> shortcut = Shortcut.fromLabel(label);
        if (shortcut.isPresent()) {
            Shortcut selected = shortcut.orElseThrow();
            if (selected.type() == MapAnchorType.SPAWN) {
                Optional<Integer> slot = parseSpawnSlot(args);
                if (slot.isEmpty()) {
                    sendSpawnUsage(player, label);
                    return true;
                }
                return setPlayerAnchor(
                        player,
                        selected.team(),
                        selected.type(),
                        slot.orElseThrow());
            }
            if (args.length != 0) {
                player.sendMessage(Component.text(
                        "/" + label, NamedTextColor.YELLOW));
                return true;
            }
            return setPlayerAnchor(player, selected.team(), selected.type(), 1);
        }

        String subcommand = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if ("workshop".equals(subcommand) && workshopCommands != null) {
            return workshopCommands.onCommand(
                    sender, command, label, tail(args));
        }
        if ("status".equals(subcommand) && args.length == 1) {
            sendStatus(player);
            return true;
        }
        if ("nexuswand".equalsIgnoreCase(label)) {
            return giveNexusWand(player, args);
        }
        if ("nexuswand".equals(subcommand)) {
            return giveNexusWand(player, tail(args));
        }
        if ("protectwand".equalsIgnoreCase(label)) {
            return giveProtectionWand(player, args);
        }
        if ("protect".equals(subcommand)) {
            return protect(player, tail(args));
        }
        if (args.length >= 2 && args.length <= 3) {
            Optional<TeamId> team = parseTeam(args[1]);
            if (team.isEmpty()) {
                sendTeamUsage(player);
                return true;
            }
            MapAnchorType type = switch (subcommand) {
                case "setspawn" -> MapAnchorType.SPAWN;
                case "setdefender" -> MapAnchorType.DEFENDER_SPAWN;
                case "setrift" -> MapAnchorType.RIFT_ENEMY_LANDING;
                default -> null;
            };
            if (type != null) {
                if (type == MapAnchorType.SPAWN) {
                    Optional<Integer> slot = parseSpawnSlot(
                            Arrays.copyOfRange(args, 2, args.length));
                    if (slot.isEmpty()) {
                        sendSpawnUsage(player, "annimap setspawn "
                                + args[1]);
                        return true;
                    }
                    return setPlayerAnchor(
                            player,
                            team.orElseThrow(),
                            type,
                            slot.orElseThrow());
                }
                if (args.length == 2) {
                    return setPlayerAnchor(
                            player, team.orElseThrow(), type, 1);
                }
            }
        }
        player.sendMessage(Component.text(ROOT_USAGE, NamedTextColor.YELLOW));
        return true;
    }

    private boolean setPlayerAnchor(
            Player player,
            TeamId team,
            MapAnchorType type,
            int spawnSlot
    ) {
        if (!isInEditableMap(player)) {
            sendWrongWorld(player);
            return true;
        }
        Location location = player.getLocation();
        if (!MapSetupRules.isSafeStandingLocation(location)) {
            player.sendMessage(Component.text(
                    "That position is unsafe: stand in two clear blocks on a solid floor.",
                    NamedTextColor.RED));
            return true;
        }
        persist(player, team, type, spawnSlot, location);
        return true;
    }

    private boolean giveNexusWand(Player player, String[] args) {
        if (args.length != 1) {
            player.sendMessage(Component.text(
                    "/annimap nexuswand <red|blue|yellow|green>",
                    NamedTextColor.YELLOW));
            return true;
        }
        Optional<TeamId> team = parseTeam(args[0]);
        if (team.isEmpty()) {
            sendTeamUsage(player);
            return true;
        }
        if (definitionFor(player).flatMap(definition ->
                definition.team(team.orElseThrow())).isEmpty()) {
            player.sendMessage(Component.text(
                    "The active map does not configure that team.", NamedTextColor.RED));
            return true;
        }

        ItemStack wand = new ItemStack(Material.STICK);
        ItemMeta meta = wand.getItemMeta();
        String teamName = displayName(team.orElseThrow());
        meta.itemName(Component.text(teamName + " Nexus Selector", teamColor(team.orElseThrow())));
        meta.lore(List.of(
                Component.text("Right-click the team's Nexus block.", NamedTextColor.GRAY),
                Component.text("Admin map setup item", NamedTextColor.DARK_GRAY)));
        meta.getPersistentDataContainer().set(
                nexusWandTeamKey,
                PersistentDataType.STRING,
                team.orElseThrow().name());
        wand.setItemMeta(meta);
        player.getInventory().addItem(wand).values().forEach(leftover ->
                player.getWorld().dropItemNaturally(player.getLocation(), leftover));
        player.sendMessage(Component.text(
                "Given " + teamName + " Nexus selector. Right-click the Nexus block.",
                NamedTextColor.GREEN));
        return true;
    }

    private boolean protect(Player player, String[] args) {
        if (args.length == 0) {
            sendProtectUsage(player);
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        return switch (action) {
            case "wand" -> args.length == 1 ? giveProtectionWand(player, new String[0])
                    : protectUsageResult(player);
            case "pos1" -> args.length == 1
                    ? setProtectionPosition(player, 1, player.getLocation())
                    : protectUsageResult(player);
            case "pos2" -> args.length == 1
                    ? setProtectionPosition(player, 2, player.getLocation())
                    : protectUsageResult(player);
            case "clear" -> args.length == 1
                    ? clearProtectionSelection(player)
                    : protectUsageResult(player);
            case "save" -> args.length == 2
                    ? saveProtection(player, args[1])
                    : protectUsageResult(player);
            case "remove" -> args.length == 2
                    ? removeProtection(player, args[1])
                    : protectUsageResult(player);
            case "status" -> args.length == 1
                    ? sendProtectionSelection(player)
                    : protectUsageResult(player);
            default -> protectUsageResult(player);
        };
    }

    private boolean giveProtectionWand(Player player, String[] args) {
        if (args.length != 0) {
            player.sendMessage(Component.text(
                    "/annimap protect wand", NamedTextColor.YELLOW));
            return true;
        }
        ItemStack wand = new ItemStack(Material.GOLDEN_AXE);
        ItemMeta meta = wand.getItemMeta();
        meta.itemName(Component.text("Protection Box Selector", NamedTextColor.GOLD));
        meta.lore(List.of(
                Component.text("Left-click a block for pos1.", NamedTextColor.GRAY),
                Component.text("Right-click a block for pos2.", NamedTextColor.GRAY),
                Component.text("Save with /annimap protect save <id>.", NamedTextColor.GRAY),
                Component.text("Admin map setup item", NamedTextColor.DARK_GRAY)));
        meta.getPersistentDataContainer().set(
                protectionWandKey,
                PersistentDataType.BYTE,
                (byte) 1);
        wand.setItemMeta(meta);
        player.getInventory().addItem(wand).values().forEach(leftover ->
                player.getWorld().dropItemNaturally(player.getLocation(), leftover));
        player.sendMessage(Component.text(
                "Given Protection Box selector. Left-click pos1, right-click pos2.",
                NamedTextColor.GREEN));
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onNexusWandUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || event.getClickedBlock() == null
                || (event.getAction() != Action.RIGHT_CLICK_BLOCK
                && event.getAction() != Action.LEFT_CLICK_BLOCK)) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null || !item.hasItemMeta()) {
            return;
        }
        if (item.getItemMeta().getPersistentDataContainer()
                .has(protectionWandKey, PersistentDataType.BYTE)) {
            handleProtectionWand(event);
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null) {
            return;
        }
        String storedTeam = item.getItemMeta().getPersistentDataContainer().get(
                nexusWandTeamKey, PersistentDataType.STRING);
        if (storedTeam == null) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!player.hasPermission(PERMISSION)) {
            player.sendMessage(Component.text(
                    "You do not have permission to edit maps.", NamedTextColor.RED));
            return;
        }
        Optional<TeamId> team = parseTeam(storedTeam);
        if (team.isEmpty() || !isInEditableMap(player)) {
            sendWrongWorld(player);
            return;
        }
        Block block = event.getClickedBlock();
        if (block.getType().isAir() || !block.getType().isSolid()) {
            player.sendMessage(Component.text(
                    "A Nexus must be a solid block.", NamedTextColor.RED));
            return;
        }
        persist(
                player,
                team.orElseThrow(),
                MapAnchorType.NEXUS,
                1,
                block.getLocation());
    }

    private void handleProtectionWand(PlayerInteractEvent event) {
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!player.hasPermission(PERMISSION)) {
            player.sendMessage(Component.text(
                    "You do not have permission to edit maps.", NamedTextColor.RED));
            return;
        }
        if (!isInEditableMap(player)) {
            sendWrongWorld(player);
            return;
        }
        int index = event.getAction() == Action.LEFT_CLICK_BLOCK ? 1 : 2;
        setProtectionPosition(player, index, event.getClickedBlock().getLocation());
    }

    private boolean setProtectionPosition(Player player, int index, Location location) {
        if (!isInEditableMap(player)) {
            sendWrongWorld(player);
            return true;
        }
        Location checked = Objects.requireNonNull(location, "location").clone();
        ProtectionSelection current = protectionSelections.getOrDefault(
                player.getUniqueId(), ProtectionSelection.empty());
        ProtectionSelection updated = index == 1
                ? current.withFirst(checked)
                : current.withSecond(checked);
        protectionSelections.put(player.getUniqueId(), updated);
        player.sendMessage(Component.text(
                "Protection pos" + index + " set to " + formatBlock(checked) + ".",
                NamedTextColor.GREEN));
        if (updated.complete()) {
            player.sendMessage(Component.text(
                    "Selection contains " + updated.blockCount()
                            + " blocks. Save it with /annimap protect save <id>.",
                    NamedTextColor.GRAY));
        }
        return true;
    }

    private boolean clearProtectionSelection(Player player) {
        protectionSelections.remove(player.getUniqueId());
        player.sendMessage(Component.text(
                "Protection selection cleared.", NamedTextColor.GREEN));
        return true;
    }

    private boolean sendProtectionSelection(Player player) {
        ProtectionSelection selection = protectionSelections.get(player.getUniqueId());
        if (selection == null) {
            player.sendMessage(Component.text(
                    "No protection selection set.", NamedTextColor.YELLOW));
            return true;
        }
        player.sendMessage(Component.text(
                "Protection selection: pos1 " + selection.first()
                        .map(MapSetupCommand::formatBlock).orElse("unset")
                        + ", pos2 " + selection.second()
                        .map(MapSetupCommand::formatBlock).orElse("unset"),
                NamedTextColor.GOLD));
        return true;
    }

    private boolean saveProtection(Player player, String regionId) {
        ProtectionSelection selection = protectionSelections.get(player.getUniqueId());
        if (selection == null || !selection.complete()) {
            player.sendMessage(Component.text(
                    "Set pos1 and pos2 first with /annimap protect pos1/pos2 or the protection wand.",
                    NamedTextColor.RED));
            return true;
        }
        Location first = selection.first().orElseThrow();
        Location second = selection.second().orElseThrow();
        if (first.getWorld() == null
                || second.getWorld() == null
                || !first.getWorld().getName().equals(second.getWorld().getName())) {
            player.sendMessage(Component.text(
                    "Protection pos1 and pos2 must be in the same map world.",
                    NamedTextColor.RED));
            return true;
        }
        Optional<ProtectionEditTarget> target = protectionTarget(first.getWorld());
        if (target.isEmpty()) {
            sendWrongWorld(player);
            return true;
        }
        persistProtection(player, target.orElseThrow(), regionId, first, second);
        return true;
    }

    private boolean removeProtection(Player player, String regionId) {
        Optional<ProtectionEditTarget> target = protectionTarget(player.getWorld());
        if (target.isEmpty()) {
            sendWrongWorld(player);
            return true;
        }
        ProtectionEditTarget checkedTarget = target.orElseThrow();
        MapDefinitionEditor.EditResult edit;
        try {
            edit = editor.removeProtectedRegion(
                    checkedTarget.relativeMapFile(),
                    checkedTarget.mapId(),
                    regionId);
        } catch (IOException | InvalidConfigurationException | RuntimeException exception) {
            player.sendMessage(Component.text(
                    "Could not remove the protection box: " + exception.getMessage(),
                    NamedTextColor.RED));
            return true;
        }
        if (checkedTarget.workshopTarget().isPresent()) {
            additionalTargets.afterAnchorSaved(checkedTarget.workshopTarget().orElseThrow());
            player.sendMessage(Component.text(
                    "Removed protection box '" + regionId + "' from "
                            + checkedTarget.displayName() + ".",
                    NamedTextColor.GREEN));
            player.sendMessage(Component.text(
                    "Backup: " + edit.backup().getFileName(),
                    NamedTextColor.DARK_GRAY));
            return true;
        }
        ConfigurationReloadResult reload = configurations.reload();
        if (!reload.successful()) {
            rollback(player, edit);
            return true;
        }
        onMapActivated.accept(MapConfigurationSettings.from(configurations.active()));
        player.sendMessage(Component.text(
                "Removed protection box '" + regionId + "' from "
                        + checkedTarget.displayName() + ".",
                NamedTextColor.GREEN));
        player.sendMessage(Component.text(
                "Backup: " + edit.backup().getFileName(),
                NamedTextColor.DARK_GRAY));
        return true;
    }

    private void persistProtection(
            Player player,
            ProtectionEditTarget target,
            String regionId,
            Location first,
            Location second
    ) {
        MapDefinitionEditor.EditResult edit;
        try {
            edit = editor.writeProtectedRegion(
                    target.relativeMapFile(),
                    target.mapId(),
                    regionId,
                    first,
                    second);
        } catch (IOException | InvalidConfigurationException | RuntimeException exception) {
            player.sendMessage(Component.text(
                    "Could not save the protection box: " + exception.getMessage(),
                    NamedTextColor.RED));
            return;
        }
        if (target.workshopTarget().isPresent()) {
            additionalTargets.afterAnchorSaved(target.workshopTarget().orElseThrow());
            protectionSaved(player, target, regionId, edit);
            return;
        }
        ConfigurationReloadResult reload = configurations.reload();
        if (!reload.successful()) {
            rollback(player, edit);
            return;
        }
        try {
            onMapActivated.accept(MapConfigurationSettings.from(configurations.active()));
        } catch (RuntimeException exception) {
            rollback(player, edit);
            return;
        }
        protectionSaved(player, target, regionId, edit);
    }

    private void protectionSaved(
            Player player,
            ProtectionEditTarget target,
            String regionId,
            MapDefinitionEditor.EditResult edit
    ) {
        player.sendMessage(Component.text(
                "Saved protection box '" + regionId + "' for "
                        + target.displayName() + ".",
                NamedTextColor.GREEN));
        player.sendMessage(Component.text(
                "Backup: " + edit.backup().getFileName(),
                NamedTextColor.DARK_GRAY));
    }

    private void persist(
            Player player,
            TeamId team,
            MapAnchorType type,
            int spawnSlot,
            Location location
    ) {
        MapConfigurationSettings beforeSettings = currentSettings.get();
        Optional<MapSetupTargetProvider.Target> additional =
                additionalTargets.target(player.getWorld());
        if (additional.isPresent()) {
            persistAdditional(
                    player,
                    team,
                    type,
                    spawnSlot,
                    location,
                    additional.orElseThrow());
            return;
        }
        if (beforeSettings.activeMap().team(team).isEmpty()) {
            player.sendMessage(Component.text(
                    "The active map does not configure that team.", NamedTextColor.RED));
            return;
        }
        String mapId = beforeSettings.activeMap().id();
        ConfigurationDocument registry = configurations.active().require("maps.yml");
        String mapFile = registry.text("maps." + mapId + ".file");
        MapDefinitionEditor.EditResult edit;
        try {
            edit = editor.write(
                    mapFile, mapId, team, type, spawnSlot, location);
        } catch (IOException | InvalidConfigurationException | RuntimeException exception) {
            player.sendMessage(Component.text(
                    "Could not save the map anchor: " + exception.getMessage(),
                    NamedTextColor.RED));
            return;
        }

        ConfigurationReloadResult reload = configurations.reload();
        if (!reload.successful()) {
            rollback(player, edit);
            return;
        }
        try {
            MapConfigurationSettings activated =
                    MapConfigurationSettings.from(configurations.active());
            if (!activated.activeMap().worldName().equals(
                    beforeSettings.activeMap().worldName())) {
                throw new IllegalStateException(
                        "A live map edit cannot change the active world");
            }
            onMapActivated.accept(activated);
        } catch (RuntimeException exception) {
            rollback(player, edit);
            return;
        }

        player.sendMessage(Component.text(
                displayName(team) + " " + anchorName(type, spawnSlot)
                        + " saved for " + beforeSettings.activeMap().displayName() + ".",
                NamedTextColor.GREEN));
        player.sendMessage(Component.text(
                "Backup: " + edit.backup().getFileName(),
                NamedTextColor.DARK_GRAY));
    }

    private void persistAdditional(
            Player player,
            TeamId team,
            MapAnchorType type,
            int spawnSlot,
            Location location,
            MapSetupTargetProvider.Target target
    ) {
        GameMapDefinition definition = additionalTargets.definition(player.getWorld())
                .orElseThrow(() -> new IllegalStateException(
                        "Workshop map definition is unavailable"));
        if (definition.team(team).isEmpty()) {
            player.sendMessage(Component.text(
                    "This map does not configure that team.", NamedTextColor.RED));
            return;
        }
        try {
            MapDefinitionEditor.EditResult edit = editor.write(
                    target.relativeMapFile(),
                    target.id(),
                    team,
                    type,
                    spawnSlot,
                    location);
            additionalTargets.afterAnchorSaved(target);
            player.sendMessage(Component.text(
                    displayName(team) + " " + anchorName(type, spawnSlot)
                            + " saved for " + target.displayName() + ".",
                    NamedTextColor.GREEN));
            player.sendMessage(Component.text(
                    "Backup: " + edit.backup().getFileName(),
                    NamedTextColor.DARK_GRAY));
        } catch (IOException | InvalidConfigurationException | RuntimeException exception) {
            player.sendMessage(Component.text(
                    "Could not save the map anchor: " + exception.getMessage(),
                    NamedTextColor.RED));
        }
    }

    private void rollback(Player player, MapDefinitionEditor.EditResult edit) {
        try {
            editor.restore(edit);
            configurations.reload();
            player.sendMessage(Component.text(
                    "The map change failed validation and was rolled back. Check the server log.",
                    NamedTextColor.RED));
        } catch (IOException | RuntimeException rollbackFailure) {
            player.sendMessage(Component.text(
                    "The map change failed and could not be rolled back automatically: "
                            + rollbackFailure.getMessage(),
                    NamedTextColor.RED));
        }
    }

    private void sendStatus(Player player) {
        GameMapDefinition definition = definitionFor(player).orElse(null);
        if (definition == null) {
            sendWrongWorld(player);
            return;
        }
        player.sendMessage(Component.text(
                definition.displayName() + " map anchors",
                NamedTextColor.GOLD));
        definition.teams().values().stream()
                .sorted((first, second) -> first.team().compareTo(second.team()))
                .forEach(team -> sendTeamStatus(player, team));
    }

    private static void sendTeamStatus(Player player, TeamMapDefinition team) {
        player.sendMessage(Component.text(
                displayName(team.team())
                        + ": spawns " + formatSpawns(team.spawns())
                        + ", defender " + format(team.defenderSpawn())
                        + ", rift " + format(team.riftEnemyLanding())
                        + ", nexus " + team.nexus().x() + ","
                        + team.nexus().y() + "," + team.nexus().z(),
                teamColor(team.team())));
    }

    private boolean isInEditableMap(Player player) {
        return definitionFor(player).isPresent();
    }

    private Optional<GameMapDefinition> definitionFor(Player player) {
        GameMapDefinition active = currentSettings.get().activeMap();
        if (player.getWorld().getName().equals(active.worldName())) {
            return Optional.of(active);
        }
        return additionalTargets.definition(player.getWorld());
    }

    private Optional<ProtectionEditTarget> protectionTarget(World world) {
        if (world == null) {
            return Optional.empty();
        }
        MapConfigurationSettings settings = currentSettings.get();
        GameMapDefinition active = settings.activeMap();
        if (world.getName().equals(active.worldName())) {
            ConfigurationDocument registry = configurations.active().require("maps.yml");
            String mapFile = registry.text("maps." + active.id() + ".file");
            return Optional.of(new ProtectionEditTarget(
                    active.id(),
                    active.displayName(),
                    mapFile,
                    Optional.empty()));
        }
        return additionalTargets.target(world)
                .map(target -> new ProtectionEditTarget(
                        target.id(),
                        target.displayName(),
                        target.relativeMapFile(),
                        Optional.of(target)));
    }

    private void sendWrongWorld(Player player) {
        player.sendMessage(Component.text(
                "Stand in active map world '"
                        + currentSettings.get().activeMap().worldName()
                        + "' or in a map workshop.",
                NamedTextColor.RED));
    }

    private static void sendTeamUsage(Player player) {
        player.sendMessage(Component.text(
                "Team must be red, blue, yellow, or green.", NamedTextColor.YELLOW));
    }

    private static void sendSpawnUsage(Player player, String command) {
        player.sendMessage(Component.text(
                "/" + command + " [1|2|3|4]",
                NamedTextColor.YELLOW));
    }

    private static boolean protectUsageResult(Player player) {
        sendProtectUsage(player);
        return true;
    }

    private static void sendProtectUsage(Player player) {
        player.sendMessage(Component.text(
                "/annimap protect <wand|pos1|pos2|save <id>|remove <id>|status|clear>",
                NamedTextColor.YELLOW));
    }

    private static String[] tail(String[] args) {
        return Arrays.copyOfRange(args, 1, args.length);
    }

    private static Optional<TeamId> parseTeam(String input) {
        try {
            return Optional.of(TeamId.valueOf(input.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static Optional<Integer> parseSpawnSlot(String[] args) {
        if (args.length == 0) {
            return Optional.of(1);
        }
        if (args.length != 1) {
            return Optional.empty();
        }
        try {
            int slot = Integer.parseInt(args[0]);
            return slot >= 1 && slot <= 4
                    ? Optional.of(slot)
                    : Optional.empty();
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }

    private static String anchorName(MapAnchorType type, int spawnSlot) {
        return switch (type) {
            case SPAWN -> "spawn " + spawnSlot;
            case DEFENDER_SPAWN -> "Defender spawn";
            case RIFT_ENEMY_LANDING -> "Rift Walker enemy landing";
            case NEXUS -> "Nexus";
        };
    }

    private static String displayName(TeamId team) {
        String lower = team.name().toLowerCase(Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private static NamedTextColor teamColor(TeamId team) {
        return switch (team) {
            case RED -> NamedTextColor.RED;
            case BLUE -> NamedTextColor.BLUE;
            case YELLOW -> NamedTextColor.YELLOW;
            case GREEN -> NamedTextColor.GREEN;
        };
    }

    private static String format(me.jadehypixel.annihilation.map.MapPoint point) {
        return String.format(
                Locale.ROOT, "%.2f,%.2f,%.2f", point.x(), point.y(), point.z());
    }

    private static String formatBlock(Location location) {
        return location.getWorld().getName() + " "
                + location.getBlockX() + ","
                + location.getBlockY() + ","
                + location.getBlockZ();
    }

    private static String formatSpawns(
            List<me.jadehypixel.annihilation.map.MapPoint> spawns
    ) {
        StringBuilder output = new StringBuilder();
        for (int index = 0; index < spawns.size(); index++) {
            if (index > 0) {
                output.append("; ");
            }
            output.append(index + 1)
                    .append("=")
                    .append(format(spawns.get(index)));
        }
        return output.toString();
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (!sender.hasPermission(PERMISSION)) {
            return List.of();
        }
        if ("nexuswand".equalsIgnoreCase(alias)) {
            return args.length == 1 ? matching(TEAM_NAMES, args[0]) : List.of();
        }
        if ("protectwand".equalsIgnoreCase(alias)) {
            return List.of();
        }
        Optional<Shortcut> shortcut = Shortcut.fromLabel(alias);
        if (shortcut.isPresent()) {
            return shortcut.orElseThrow().type() == MapAnchorType.SPAWN
                    && args.length == 1
                    ? matching(SPAWN_SLOTS, args[0])
                    : List.of();
        }
        if (args.length >= 2
                && "workshop".equalsIgnoreCase(args[0])
                && workshopCommands != null) {
            return workshopCommands.onTabComplete(
                    sender,
                    command,
                    alias,
                    Arrays.copyOfRange(args, 1, args.length));
        }
        if (args.length == 1) {
            return matching(SUBCOMMANDS, args[0]);
        }
        if (args.length == 2 && !"status".equalsIgnoreCase(args[0])) {
            if ("protect".equalsIgnoreCase(args[0])) {
                return matching(List.of("wand", "pos1", "pos2", "save",
                        "remove", "status", "clear"), args[1]);
            }
            return matching(TEAM_NAMES, args[1]);
        }
        if (args.length == 3
                && "setspawn".equalsIgnoreCase(args[0])) {
            return matching(SPAWN_SLOTS, args[2]);
        }
        return List.of();
    }

    private static List<String> matching(List<String> options, String input) {
        String prefix = input.toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.startsWith(prefix)).toList();
    }

    private record ProtectionSelection(
            Optional<Location> first,
            Optional<Location> second
    ) {
        private ProtectionSelection {
            first = first.map(Location::clone);
            second = second.map(Location::clone);
        }

        private static ProtectionSelection empty() {
            return new ProtectionSelection(Optional.empty(), Optional.empty());
        }

        private ProtectionSelection withFirst(Location location) {
            return new ProtectionSelection(Optional.of(location), second);
        }

        private ProtectionSelection withSecond(Location location) {
            return new ProtectionSelection(first, Optional.of(location));
        }

        private boolean complete() {
            return first.isPresent() && second.isPresent();
        }

        private long blockCount() {
            Location a = first.orElseThrow();
            Location b = second.orElseThrow();
            return ((long) Math.abs(a.getBlockX() - b.getBlockX()) + 1L)
                    * ((long) Math.abs(a.getBlockY() - b.getBlockY()) + 1L)
                    * ((long) Math.abs(a.getBlockZ() - b.getBlockZ()) + 1L);
        }
    }

    private record ProtectionEditTarget(
            String mapId,
            String displayName,
            String relativeMapFile,
            Optional<MapSetupTargetProvider.Target> workshopTarget
    ) {
        private ProtectionEditTarget {
            Objects.requireNonNull(mapId, "mapId");
            Objects.requireNonNull(displayName, "displayName");
            Objects.requireNonNull(relativeMapFile, "relativeMapFile");
            workshopTarget = Objects.requireNonNull(workshopTarget, "workshopTarget");
        }
    }

    private record Shortcut(TeamId team, MapAnchorType type) {
        private static Optional<Shortcut> fromLabel(String label) {
            String normalized = label.toLowerCase(Locale.ROOT);
            for (TeamId team : TeamId.values()) {
                String teamName = team.name().toLowerCase(Locale.ROOT);
                if (normalized.equals("set" + teamName + "spawn")) {
                    return Optional.of(new Shortcut(team, MapAnchorType.SPAWN));
                }
                if (normalized.equals("set" + teamName + "defspawn")) {
                    return Optional.of(new Shortcut(team, MapAnchorType.DEFENDER_SPAWN));
                }
                if (normalized.equals("set" + teamName + "rift")) {
                    return Optional.of(new Shortcut(team, MapAnchorType.RIFT_ENEMY_LANDING));
                }
            }
            return Optional.empty();
        }
    }
}
