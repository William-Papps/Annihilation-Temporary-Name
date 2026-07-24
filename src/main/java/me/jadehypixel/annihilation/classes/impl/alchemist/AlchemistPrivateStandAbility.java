package me.jadehypixel.annihilation.classes.impl.alchemist;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.object.BlockObjectIndex;
import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.classes.object.OwnedBlockObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BrewingStand;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BrewingStartEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

final class AlchemistPrivateStandAbility implements Listener {
    private final ClassEnvironment environment;
    private final AlchemistSettings settings;
    private final ClassItemDefinition standDefinition;
    private final BlockObjectIndex<StandMarker> stands = new BlockObjectIndex<>();

    AlchemistPrivateStandAbility(
            ClassEnvironment environment,
            AlchemistSettings settings,
            ClassItemDefinition standDefinition
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.standDefinition = Objects.requireNonNull(standDefinition, "standDefinition");
    }

    void onUnequip(UUID ownerId) {
        for (Map.Entry<BlockPosition, OwnedBlockObject<StandMarker>> entry
                : stands.ownedBy(ownerId)) {
            removeStand(entry.getKey(), false);
        }
    }

    void onRoundEnd() {
        for (Map.Entry<BlockPosition, OwnedBlockObject<StandMarker>> entry
                : stands.entries()) {
            removeStand(entry.getKey(), false);
        }
        stands.clear();
    }

    int placedStandCount() {
        return stands.size();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onStandPlaceGuard(BlockPlaceEvent event) {
        if (!isStandItem(event.getItemInHand())) {
            return;
        }
        Player player = event.getPlayer();
        if (!environment.activeClassGuard().isActive(player, OfficialClassIds.ALCHEMIST)) {
            event.setCancelled(true);
            return;
        }
        if (!stands.ownedBy(player.getUniqueId()).isEmpty()) {
            event.setCancelled(true);
            player.sendActionBar(Component.text(
                    "You already have an Alchemist's Brewing Stand placed.",
                    NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onStandPlaced(BlockPlaceEvent event) {
        if (isStandItem(event.getItemInHand())
                && event.getBlockPlaced().getType() == Material.BREWING_STAND) {
            stands.put(
                    BlockPosition.from(event.getBlockPlaced().getLocation()),
                    event.getPlayer().getUniqueId(),
                    StandMarker.INSTANCE);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onStandBreak(BlockBreakEvent event) {
        BlockPosition position = BlockPosition.from(event.getBlock().getLocation());
        OwnedBlockObject<StandMarker> stand = stands.find(position).orElse(null);
        if (stand == null) {
            return;
        }

        event.setCancelled(true);
        Player breaker = event.getPlayer();
        if (breaker.getUniqueId().equals(stand.ownerId())
                || environment.teams().areEnemies(
                breaker.getUniqueId(), stand.ownerId())) {
            removeStand(position, true);
            return;
        }
        breaker.sendActionBar(Component.text(
                "A teammate's private brewing stand cannot be broken.",
                NamedTextColor.RED));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onStandInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null
                || (event.getAction() != Action.LEFT_CLICK_BLOCK
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)) {
            return;
        }
        BlockPosition position = BlockPosition.from(event.getClickedBlock().getLocation());
        OwnedBlockObject<StandMarker> stand = stands.find(position).orElse(null);
        if (stand == null || event.getPlayer().getUniqueId().equals(stand.ownerId())) {
            return;
        }

        event.setCancelled(true);
        Player player = event.getPlayer();
        if (environment.teams().areEnemies(player.getUniqueId(), stand.ownerId())) {
            removeStand(position, true);
        } else {
            player.sendActionBar(Component.text(
                    "This is a private brewing stand.", NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onStandInventoryOpen(InventoryOpenEvent event) {
        Optional<OwnedBlockObject<StandMarker>> stand = find(event.getInventory());
        if (stand.isEmpty() || !(event.getPlayer() instanceof Player player)
                || player.getUniqueId().equals(stand.get().ownerId())) {
            return;
        }
        event.setCancelled(true);
        player.sendActionBar(Component.text(
                "This is a private brewing stand.", NamedTextColor.RED));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onStandInventoryMove(InventoryMoveItemEvent event) {
        if (find(event.getSource()).isPresent() || find(event.getDestination()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onBrewingStart(BrewingStartEvent event) {
        if (stands.find(BlockPosition.from(event.getBlock().getLocation())).isEmpty()) {
            return;
        }
        int halved = Math.max(1, (int) Math.ceil(
                event.getRecipeBrewTime() * settings.standBrewTimeMultiplier()));
        event.setRecipeBrewTime(halved);
        event.setBrewingTime(halved);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplosion(EntityExplodeEvent event) {
        protectExplodedStands(event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplosion(BlockExplodeEvent event) {
        protectExplodedStands(event.blockList());
    }

    private void protectExplodedStands(List<Block> explosionBlocks) {
        for (Block block : new ArrayList<>(explosionBlocks)) {
            BlockPosition position = BlockPosition.from(block.getLocation());
            if (stands.find(position).isEmpty()) {
                continue;
            }
            explosionBlocks.remove(block);
            removeStand(position, true);
        }
    }

    private void removeStand(BlockPosition position, boolean returnStand) {
        OwnedBlockObject<StandMarker> removed = stands.remove(position).orElse(null);
        if (removed == null) {
            return;
        }

        Block block = resolve(position);
        if (block != null && block.getState() instanceof BrewingStand brewingStand) {
            Inventory inventory = brewingStand.getInventory();
            for (HumanEntity viewer : List.copyOf(inventory.getViewers())) {
                viewer.closeInventory();
            }
            Location dropLocation = block.getLocation().add(0.5D, 0.5D, 0.5D);
            for (ItemStack item : inventory.getContents()) {
                if (item != null && !item.getType().isAir()) {
                    block.getWorld().dropItemNaturally(dropLocation, item.clone());
                }
            }
            inventory.clear();
            block.setType(Material.AIR, false);
        }
        if (returnStand) {
            returnStandToOwner(removed.ownerId());
        }
    }

    private void returnStandToOwner(UUID ownerId) {
        Player owner = Bukkit.getPlayer(ownerId);
        if (owner == null || !owner.isOnline()) {
            return;
        }
        ItemStack item = environment.itemFactory().create(standDefinition);
        HashMap<Integer, ItemStack> leftovers = owner.getInventory().addItem(item);
        for (ItemStack leftover : leftovers.values()) {
            Item dropped = owner.getWorld().dropItemNaturally(owner.getLocation(), leftover);
            dropped.setOwner(ownerId);
            dropped.setPickupDelay(0);
        }
    }

    private Optional<OwnedBlockObject<StandMarker>> find(Inventory inventory) {
        Location location = inventory.getLocation();
        return location == null ? Optional.empty() : stands.find(BlockPosition.from(location));
    }

    private boolean isStandItem(ItemStack item) {
        return environment.itemTagger().is(item, standDefinition.id());
    }

    private static Block resolve(BlockPosition position) {
        World world = Bukkit.getWorld(position.worldId());
        return world == null ? null : world.getBlockAt(position.x(), position.y(), position.z());
    }

    private enum StandMarker {
        INSTANCE
    }
}
