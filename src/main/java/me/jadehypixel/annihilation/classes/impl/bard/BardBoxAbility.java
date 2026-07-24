package me.jadehypixel.annihilation.classes.impl.bard;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemPolicy;
import me.jadehypixel.annihilation.classes.object.BlockObjectIndex;
import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Jukebox;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;

import java.time.Duration;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;

/** Owns persistent Bard boxes independently of the owner's current life. */
final class BardBoxAbility implements Listener {
    private static final String PLACEMENT_COOLDOWN = "placement";
    private static final String SWITCH_COOLDOWN = "switch";
    private static final int MENU_SIZE = 9;
    private static final Map<BardSong, Integer> SONG_SLOTS = songSlots();

    private final ClassEnvironment environment;
    private final BardSettings settings;
    private final ClassItemId buffboxItem;
    private final BardWeaknessCompensation weaknessCompensation;
    private final BlockObjectIndex<BardBox> boxes = new BlockObjectIndex<>();
    private final Map<UUID, BardBox> boxesByOwner = new java.util.HashMap<>();

    BardBoxAbility(
            ClassEnvironment environment,
            BardSettings settings,
            ClassItemId buffboxItem,
            BardWeaknessCompensation weaknessCompensation
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.buffboxItem = Objects.requireNonNull(buffboxItem, "buffboxItem");
        this.weaknessCompensation = Objects.requireNonNull(
                weaknessCompensation, "weaknessCompensation");
        environment.scheduler().runRepeating(
                settings.effectPeriodTicks(),
                settings.effectPeriodTicks(),
                this::pulseEffects);
        environment.scheduler().runRepeating(
                settings.particlePeriodTicks(),
                settings.particlePeriodTicks(),
                this::validateRenderAndLoopSongs);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBuffboxPlace(BlockPlaceEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || event.getBlockPlaced().getType() != Material.JUKEBOX
                || !environment.itemTagger().is(event.getItemInHand(), buffboxItem)) {
            return;
        }

        Player player = event.getPlayer();
        if (!environment.activeClassGuard().isActive(player, OfficialClassIds.BARD)) {
            event.setCancelled(true);
            return;
        }
        if (boxesByOwner.containsKey(player.getUniqueId())) {
            event.setCancelled(true);
            player.sendActionBar(Component.text(
                    "You already have a Buffbox. Right-click its item in air to recall it.",
                    NamedTextColor.RED));
            return;
        }

        CooldownKey placementKey = placementKey(player.getUniqueId());
        if (!environment.cooldowns().isReady(placementKey)) {
            event.setCancelled(true);
            environment.cooldownDisplay().show(
                    player, "Buffbox", environment.cooldowns().remaining(placementKey));
            return;
        }

        Location location = event.getBlockPlaced().getLocation();
        if (!environment.regions().isInsidePlayableMap(location)
                || environment.regions().isProtectedFor(player.getUniqueId(), location)
                || environment.regions().isInsideBossArena(location)) {
            event.setCancelled(true);
            player.sendActionBar(Component.text(
                    "You cannot place a Buffbox here.", NamedTextColor.RED));
            return;
        }

        TeamId ownerTeam = environment.teams().teamOf(player.getUniqueId()).orElse(null);
        if (ownerTeam == null) {
            event.setCancelled(true);
            player.sendActionBar(Component.text(
                    "Join a team before placing a Buffbox.", NamedTextColor.RED));
            return;
        }

        BlockPosition position = BlockPosition.from(location);
        if (boxes.find(position).isPresent()) {
            event.setCancelled(true);
            return;
        }

        BardBox box = new BardBox(
                player.getUniqueId(),
                ownerTeam,
                position,
                event.getBlockReplacedState().getBlockData());
        boxes.put(position, player.getUniqueId(), box);
        boxesByOwner.put(player.getUniqueId(), box);
        player.sendActionBar(Component.text(
                "Buffbox placed. Right-click it to choose a song.", NamedTextColor.AQUA));

        int heldSlot = player.getInventory().getHeldItemSlot();
        normalizeController(player, true, heldSlot);
        environment.scheduler().runLater(1L, () -> {
            if (boxesByOwner.get(player.getUniqueId()) == box
                    && environment.activeClassGuard().isActive(player, OfficialClassIds.BARD)) {
                normalizeController(player, true, heldSlot);
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBuffboxInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Player player = event.getPlayer();
        if (event.getAction() == Action.RIGHT_CLICK_AIR
                && environment.itemTagger().is(event.getItem(), buffboxItem)
                && environment.activeClassGuard().isActive(player, OfficialClassIds.BARD)) {
            BardBox owned = boxesByOwner.get(player.getUniqueId());
            if (owned != null) {
                event.setCancelled(true);
                removeBox(
                        owned,
                        DestroyCause.RECALLED,
                        true,
                        settings.ownerReplacementCooldown());
            }
            return;
        }

        if (event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null) {
            return;
        }
        BardBox box = boxAt(event.getClickedBlock()).orElse(null);
        if (box == null) {
            return;
        }

        // Gentle Iridium explicitly permits placing a block while sneak-pointing at a Buffbox.
        if (player.isSneaking() && event.isBlockInHand()) {
            return;
        }
        event.setCancelled(true);

        TeamId playerTeam = environment.teams().teamOf(player.getUniqueId()).orElse(null);
        if (box.ownerId().equals(player.getUniqueId())) {
            if (!environment.activeClassGuard().isActive(player, OfficialClassIds.BARD)) {
                player.sendActionBar(Component.text(
                        "Select Bard to control this Buffbox.", NamedTextColor.RED));
                return;
            }
            openMenu(player, box);
        } else if (box.ownerTeam() == playerTeam) {
            showCurrentEffect(player, box);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBuffboxBreak(BlockBreakEvent event) {
        BardBox box = boxAt(event.getBlock()).orElse(null);
        if (box == null) {
            return;
        }
        event.setCancelled(true);
        event.setDropItems(false);
        event.setExpToDrop(0);

        Player breaker = event.getPlayer();
        if (box.ownerId().equals(breaker.getUniqueId())) {
            removeBox(
                    box,
                    DestroyCause.OWNER_BREAK,
                    true,
                    settings.ownerReplacementCooldown());
            return;
        }

        TeamId breakerTeam = environment.teams().teamOf(breaker.getUniqueId()).orElse(null);
        if (breakerTeam == null || breakerTeam == box.ownerTeam()) {
            breaker.sendActionBar(Component.text(
                    "You cannot break a teammate's Buffbox.", NamedTextColor.RED));
            return;
        }
        removeBox(
                box,
                DestroyCause.ENEMY_BREAK,
                true,
                settings.enemyReplacementCooldown());
        breaker.sendActionBar(Component.text(
                "Enemy Buffbox destroyed.", NamedTextColor.AQUA));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSongClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof BardMenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || !player.getUniqueId().equals(holder.viewerId())
                || !player.getUniqueId().equals(holder.ownerId())
                || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }

        BardSong selected = songAtSlot(event.getRawSlot()).orElse(null);
        if (selected == null) {
            return;
        }
        BardBox box = boxes.find(holder.position())
                .map(object -> object.value())
                .orElse(null);
        if (box == null || !box.ownerId().equals(player.getUniqueId())) {
            player.closeInventory();
            return;
        }
        if (selectSong(player, selected)) {
            populateMenu(event.getView().getTopInventory(), box);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSongDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof BardMenuHolder)) {
            return;
        }
        int topSize = event.getView().getTopInventory().getSize();
        if (event.getRawSlots().stream().anyMatch(slot -> slot < topSize)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> boxAt(block).isPresent())
                || event.getBlocks().stream()
                        .map(block -> block.getRelative(event.getDirection()))
                        .anyMatch(block -> boxAt(block).isPresent())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> boxAt(block).isPresent())
                || event.getBlocks().stream()
                        .map(block -> block.getRelative(event.getDirection()))
                        .anyMatch(block -> boxAt(block).isPresent())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> boxAt(block).isPresent());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> boxAt(block).isPresent());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (boxAt(event.getBlock()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPhysics(BlockPhysicsEvent event) {
        if (boxAt(event.getBlock()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBurn(BlockBurnEvent event) {
        if (boxAt(event.getBlock()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFluidFlow(BlockFromToEvent event) {
        if (boxAt(event.getToBlock()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryMove(InventoryMoveItemEvent event) {
        if (trackedJukebox(event.getSource().getHolder())
                || trackedJukebox(event.getDestination().getHolder())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        refreshControllerAfterInventoryLoad(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        refreshControllerAfterInventoryLoad(event.getPlayer());
    }

    boolean selectSong(Player player, BardSong song) {
        Objects.requireNonNull(player, "player");
        BardSong checkedSong = Objects.requireNonNull(song, "song");
        BardBox box = boxesByOwner.get(player.getUniqueId());
        if (box == null
                || !environment.activeClassGuard().isActive(player, OfficialClassIds.BARD)) {
            return false;
        }
        if (box.activeSong().orElse(null) == checkedSong) {
            player.sendActionBar(Component.text(
                    checkedSong.displayName() + " is already active.", NamedTextColor.AQUA));
            return false;
        }

        CooldownKey switchKey = switchKey(player.getUniqueId());
        if (!environment.cooldowns().isReady(switchKey)) {
            environment.cooldownDisplay().show(
                    player, "Song switch", environment.cooldowns().remaining(switchKey));
            return false;
        }
        CooldownKey songKey = songKey(player.getUniqueId(), checkedSong);
        if (!environment.cooldowns().isReady(songKey)) {
            environment.cooldownDisplay().show(
                    player,
                    checkedSong.displayName(),
                    environment.cooldowns().remaining(songKey));
            return false;
        }

        box.select(checkedSong);
        environment.cooldowns().start(switchKey, settings.switchCooldown());
        environment.cooldowns().start(songKey, settings.songCooldown());
        synchronizeJukebox(box, true);
        player.sendActionBar(Component.text(
                "Now playing " + checkedSong.displayName() + ".", NamedTextColor.AQUA));
        return true;
    }

    void pulseEffects() {
        for (BardBox box : List.copyOf(boxesByOwner.values())) {
            BardSong song = box.activeSong().orElse(null);
            Location center = centerOf(box.position());
            if (song == null || center == null || center.getWorld() == null) {
                continue;
            }
            int durationTicks = durationTicks(settings.effectDuration(song));
            for (Player player : center.getWorld().getNearbyPlayers(
                    center, settings.effectRadius())) {
                TeamId playerTeam = environment.teams().teamOf(
                        player.getUniqueId()).orElse(null);
                if (!BardEffectRules.targets(song, box.ownerTeam(), playerTeam)
                        || !BardEffectRules.canApply(
                        player.getPotionEffect(song.effectType()))) {
                    continue;
                }
                boolean applied = player.addPotionEffect(new PotionEffect(
                        song.effectType(),
                        durationTicks,
                        song.amplifier(),
                        true,
                        true,
                        true));
                if (applied && song == BardSong.INTIMIDATE) {
                    weaknessCompensation.track(player);
                }
            }
        }
    }

    void onResourceRegeneration(Location location) {
        BardBox box = boxes.find(BlockPosition.from(location))
                .map(object -> object.value())
                .orElse(null);
        if (box != null) {
            removeBox(
                    box,
                    DestroyCause.RESOURCE_REGENERATION,
                    true,
                    settings.ownerReplacementCooldown());
        }
    }

    void onRoundEnd() {
        for (BardBox box : List.copyOf(boxesByOwner.values())) {
            removeBox(box, DestroyCause.ROUND_END, true, null);
        }
        boxes.clear();
        boxesByOwner.clear();
        environment.cooldowns().clear(OfficialClassIds.BARD);
        weaknessCompensation.clearRound();
        closeAllMenus();
    }

    void removeOwnedBy(UUID ownerId) {
        BardBox box = boxesByOwner.get(Objects.requireNonNull(ownerId, "ownerId"));
        if (box != null) {
            removeBox(box, DestroyCause.CLASS_CHANGE, true, null);
        }
    }

    int boxCount() {
        return boxes.size();
    }

    Optional<BardSong> activeSong(UUID ownerId) {
        BardBox box = boxesByOwner.get(Objects.requireNonNull(ownerId, "ownerId"));
        return box == null ? Optional.empty() : box.activeSong();
    }

    private void validateRenderAndLoopSongs() {
        for (BardBox box : List.copyOf(boxesByOwner.values())) {
            Block block = blockAt(box.position());
            if (block == null || block.getType() != Material.JUKEBOX) {
                removeBox(
                        box,
                        DestroyCause.INVALIDATED,
                        false,
                        settings.ownerReplacementCooldown());
                continue;
            }
            if (box.activeSong().isEmpty()) {
                continue;
            }
            synchronizeJukebox(box, false);
            renderNotes(box);
        }
    }

    private void renderNotes(BardBox box) {
        Location center = centerOf(box.position());
        if (center == null || center.getWorld() == null) {
            return;
        }
        double radius = box.nextParticleRadius(settings.effectRadius());
        int points = Math.max(8, Math.min(32, (int) Math.ceil(radius * 2.0D)));
        try {
            for (int point = 0; point < points; point++) {
                double angle = Math.PI * 2.0D * point / points;
                Location note = center.clone().add(
                        Math.cos(angle) * radius,
                        0.65D,
                        Math.sin(angle) * radius);
                center.getWorld().spawnParticle(
                        Particle.NOTE, note, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        } catch (RuntimeException unsupportedMockOperation) {
            environment.plugin().getLogger().log(
                    Level.FINE, "Could not render Bard note particles", unsupportedMockOperation);
        }
    }

    private void synchronizeJukebox(BardBox box, boolean forceRecord) {
        BardSong song = box.activeSong().orElse(null);
        Block block = blockAt(box.position());
        if (song == null || block == null || !(block.getState() instanceof Jukebox jukebox)) {
            return;
        }
        try {
            ItemStack current = jukebox.getInventory().getItem(0);
            if (forceRecord || current == null || current.getType() != song.recordMaterial()) {
                jukebox.getInventory().setItem(0, new ItemStack(song.recordMaterial()));
            }
            if (!jukebox.isPlaying()) {
                jukebox.startPlaying();
            }
        } catch (RuntimeException unsupportedMockOperation) {
            environment.plugin().getLogger().log(
                    Level.FINE, "Could not synchronize Bard jukebox audio", unsupportedMockOperation);
        }
    }

    private void stopJukebox(BardBox box) {
        Block block = blockAt(box.position());
        if (block == null || !(block.getState() instanceof Jukebox jukebox)) {
            return;
        }
        try {
            jukebox.stopPlaying();
            jukebox.getInventory().clear();
        } catch (RuntimeException unsupportedMockOperation) {
            environment.plugin().getLogger().log(
                    Level.FINE, "Could not stop Bard jukebox audio", unsupportedMockOperation);
        }
    }

    private void openMenu(Player player, BardBox box) {
        Inventory inventory = environment.menus().openChest(
                player,
                new BardMenuHolder(player.getUniqueId(), box.ownerId(), box.position()),
                MENU_SIZE,
                Component.text("Buffbox Songs", NamedTextColor.DARK_PURPLE));
        populateMenu(inventory, box);
    }

    private void populateMenu(Inventory inventory, BardBox box) {
        inventory.clear();
        for (BardSong song : BardSong.values()) {
            inventory.setItem(SONG_SLOTS.get(song), songItem(song, box));
        }
    }

    private ItemStack songItem(BardSong song, BardBox box) {
        ItemStack item = new ItemStack(song.recordMaterial());
        ItemMeta meta = item.getItemMeta();
        NamedTextColor relationColor = song.audience() == BardSong.Audience.ALLIES
                ? NamedTextColor.GREEN
                : NamedTextColor.RED;
        meta.displayName(Component.text(song.displayName(), relationColor)
                .decoration(TextDecoration.ITALIC, false));
        java.util.ArrayList<Component> lore = new java.util.ArrayList<>();
        String target = song.audience() == BardSong.Audience.ALLIES ? "Allies: " : "Enemies: ";
        lore.add(Component.text(target + song.effectDescription(), relationColor)
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text(
                        "Effect duration: " + settings.effectDuration(song).toSeconds() + "s",
                        NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false));
        if (box.activeSong().orElse(null) == song) {
            lore.add(Component.text("Active", NamedTextColor.AQUA)
                    .decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private void showCurrentEffect(Player player, BardBox box) {
        BardSong song = box.activeSong().orElse(null);
        if (song == null) {
            player.sendActionBar(Component.text(
                    "This Buffbox is not playing a song.", NamedTextColor.YELLOW));
            return;
        }
        player.sendActionBar(Component.text(
                song.displayName() + ": " + song.effectDescription(),
                song.audience() == BardSong.Audience.ALLIES
                        ? NamedTextColor.GREEN
                        : NamedTextColor.RED));
    }

    private void removeBox(
            BardBox box,
            DestroyCause cause,
            boolean restoreBlock,
            Duration replacementCooldown
    ) {
        BardBox current = boxesByOwner.get(box.ownerId());
        if (current != box) {
            return;
        }
        boxesByOwner.remove(box.ownerId());
        boxes.remove(box.position());
        stopJukebox(box);
        if (restoreBlock) {
            Block block = blockAt(box.position());
            if (block != null) {
                block.setBlockData(box.originalBlockData(), false);
            }
        }
        if (replacementCooldown != null) {
            environment.cooldowns().start(
                    placementKey(box.ownerId()), replacementCooldown);
        }
        closeMenusFor(box);

        Player owner = Bukkit.getPlayer(box.ownerId());
        if (owner != null && owner.isOnline()) {
            if (environment.activeClassGuard().isActive(owner, OfficialClassIds.BARD)) {
                normalizeController(owner, false, owner.getInventory().getHeldItemSlot());
            }
            if (cause != DestroyCause.ROUND_END) {
                owner.sendActionBar(Component.text(cause.ownerMessage, cause.messageColor));
                owner.playSound(owner.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.7F, 1.2F);
            }
        }
    }

    private void refreshControllerAfterInventoryLoad(Player player) {
        environment.scheduler().runLater(2L, () -> {
            BardBox box = boxesByOwner.get(player.getUniqueId());
            if (box != null
                    && environment.activeClassGuard().isActive(player, OfficialClassIds.BARD)) {
                normalizeController(player, true, player.getInventory().getHeldItemSlot());
            }
        });
    }

    private void normalizeController(Player player, boolean recall, int preferredSlot) {
        PlayerInventory inventory = player.getInventory();
        int discoveredSlot = -1;
        ItemStack[] storage = inventory.getStorageContents();
        for (int slot = 0; slot < storage.length; slot++) {
            if (environment.itemTagger().is(storage[slot], buffboxItem)) {
                if (discoveredSlot < 0) {
                    discoveredSlot = slot;
                }
                inventory.setItem(slot, null);
            }
        }

        int destination = discoveredSlot >= 0 ? discoveredSlot : preferredSlot;
        if (destination < 0 || destination >= storage.length
                || inventory.getItem(destination) != null) {
            destination = inventory.firstEmpty();
        }
        if (destination >= 0) {
            inventory.setItem(destination, environment.itemFactory().create(
                    controllerDefinition(recall)));
        }
    }

    private ClassItemDefinition controllerDefinition(boolean recall) {
        return new ClassItemDefinition(
                buffboxItem,
                "minecraft:jukebox",
                1,
                recall ? "Recall BuffBox" : "Buffbox",
                List.of(recall
                        ? "Right-click in air to recall your placed Buffbox."
                        : "Place and right-click it to select a song."),
                Map.of(),
                false,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
    }

    private Optional<BardBox> boxAt(Block block) {
        return boxes.find(BlockPosition.from(block.getLocation()))
                .map(object -> object.value());
    }

    private boolean trackedJukebox(InventoryHolder holder) {
        return holder instanceof Jukebox jukebox
                && boxes.find(BlockPosition.from(jukebox.getLocation())).isPresent();
    }

    private Block blockAt(BlockPosition position) {
        World world = environment.plugin().getServer().getWorld(position.worldId());
        return world == null ? null : world.getBlockAt(position.x(), position.y(), position.z());
    }

    private Location centerOf(BlockPosition position) {
        World world = environment.plugin().getServer().getWorld(position.worldId());
        return world == null ? null : new Location(
                world, position.x() + 0.5D, position.y() + 0.5D, position.z() + 0.5D);
    }

    private void closeMenusFor(BardBox box) {
        for (Player player : environment.plugin().getServer().getOnlinePlayers()) {
            Inventory top = player.getOpenInventory().getTopInventory();
            if (top != null && top.getHolder() instanceof BardMenuHolder holder
                    && holder.position().equals(box.position())) {
                player.closeInventory();
            }
        }
    }

    private void closeAllMenus() {
        for (Player player : environment.plugin().getServer().getOnlinePlayers()) {
            Inventory top = player.getOpenInventory().getTopInventory();
            if (top != null && top.getHolder() instanceof BardMenuHolder) {
                player.closeInventory();
            }
        }
    }

    private static int durationTicks(Duration duration) {
        long ticks = Math.max(1L, (duration.toMillis() + 49L) / 50L);
        return (int) Math.min(Integer.MAX_VALUE, ticks);
    }

    private static CooldownKey placementKey(UUID ownerId) {
        return cooldownKey(PLACEMENT_COOLDOWN, ownerId);
    }

    private static CooldownKey switchKey(UUID ownerId) {
        return cooldownKey(SWITCH_COOLDOWN, ownerId);
    }

    private static CooldownKey songKey(UUID ownerId, BardSong song) {
        return cooldownKey("song_" + song.name().toLowerCase(java.util.Locale.ROOT), ownerId);
    }

    private static CooldownKey cooldownKey(String ability, UUID ownerId) {
        return new CooldownKey(
                OfficialClassIds.BARD,
                ability,
                CooldownScope.PLAYER,
                ownerId.toString());
    }

    private static Optional<BardSong> songAtSlot(int slot) {
        return SONG_SLOTS.entrySet().stream()
                .filter(entry -> entry.getValue() == slot)
                .map(Map.Entry::getKey)
                .findFirst();
    }

    private static Map<BardSong, Integer> songSlots() {
        EnumMap<BardSong, Integer> slots = new EnumMap<>(BardSong.class);
        slots.put(BardSong.INVIGORATE, 1);
        slots.put(BardSong.ENLIGHTEN, 3);
        slots.put(BardSong.INTIMIDATE, 5);
        slots.put(BardSong.SHACKLE, 7);
        return Map.copyOf(slots);
    }

    private enum DestroyCause {
        RECALLED("Buffbox recalled. Replacement cooldown started.", NamedTextColor.AQUA),
        OWNER_BREAK("Buffbox removed. Replacement cooldown started.", NamedTextColor.AQUA),
        ENEMY_BREAK("Your Buffbox was destroyed. Replacement cooldown started.", NamedTextColor.RED),
        RESOURCE_REGENERATION("Your Buffbox was removed by a regenerating resource.", NamedTextColor.RED),
        INVALIDATED("Your Buffbox was removed because its block changed.", NamedTextColor.RED),
        CLASS_CHANGE("Your Buffbox was removed when you changed class.", NamedTextColor.GRAY),
        ROUND_END("", NamedTextColor.GRAY);

        private final String ownerMessage;
        private final NamedTextColor messageColor;

        DestroyCause(String ownerMessage, NamedTextColor messageColor) {
            this.ownerMessage = ownerMessage;
            this.messageColor = messageColor;
        }
    }
}
