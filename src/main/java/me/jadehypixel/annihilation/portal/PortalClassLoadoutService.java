package me.jadehypixel.annihilation.portal;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.item.EquipmentPosition;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.item.LoadoutEntry;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.stash.ItemStashService;
import me.jadehypixel.annihilation.stash.StashSourceType;
import org.bukkit.Color;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Applies a portal-selected class without using the destructive spawn loadout
 * path. Only positively tagged old-class items are removed.
 */
public final class PortalClassLoadoutService {
    private final ClassFramework classes;
    private final ItemStashService stash;
    private final Consumer<Player> transitionCleanup;

    public PortalClassLoadoutService(ClassFramework classes, ItemStashService stash) {
        this(classes, stash, ignored -> {
        });
    }

    public PortalClassLoadoutService(
            ClassFramework classes,
            ItemStashService stash,
            Consumer<Player> transitionCleanup
    ) {
        this.classes = Objects.requireNonNull(classes, "classes");
        this.stash = Objects.requireNonNull(stash, "stash");
        this.transitionCleanup = Objects.requireNonNull(
                transitionCleanup, "transitionCleanup");
    }

    public Result change(
            Player player,
            ClassId next,
            Map<Integer, String> savedLayout,
            Color teamColor,
            String matchId
    ) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(next, "next");
        Optional<ClassId> previous = classes.players().active(player.getUniqueId());
        if (previous.filter(next::equals).isPresent()) {
            return Result.SAME_CLASS;
        }

        previous.ifPresent(classId -> removeTaggedItems(player, classId));
        classes.players().deactivate(
                player.getUniqueId(), UnequipReason.CLASS_CHANGE);
        transitionCleanup.accept(player);
        classes.players().select(player.getUniqueId(), next);
        classes.players().activate(player.getUniqueId(), next);

        List<ItemStack> overflow = new ArrayList<>();
        for (LoadoutEntry entry : classes.registry().require(next).loadout().entries()) {
            if (!StarterGearReplacementPolicy.shouldIssue(
                    entry.item(), playerItems(player))) {
                continue;
            }
            ItemStack item = classes.itemFactory().create(entry.item());
            if (item.getItemMeta() instanceof LeatherArmorMeta leather) {
                leather.setColor(teamColor);
                item.setItemMeta(leather);
            }
            if (entry.defaultPosition() instanceof EquipmentPosition equipment) {
                if (!placeEquipmentIfEmpty(player, equipment, item)) {
                    placeInventory(player, item, overflow);
                }
                continue;
            }
            InventoryPosition position = (InventoryPosition) entry.defaultPosition();
            int preferred = savedLayout.entrySet().stream()
                    .filter(layout -> layout.getValue().equals(entry.item().id().itemId()))
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElse(position.slot());
            if (preferred >= 0 && preferred < 36
                    && empty(player.getInventory().getItem(preferred))) {
                player.getInventory().setItem(preferred, item);
            } else {
                placeInventory(player, item, overflow);
            }
        }
        overflow.forEach(item -> stash.store(
                player.getUniqueId(),
                item,
                StashSourceType.CLASS_ITEM,
                next.value(),
                matchId,
                Optional.empty(),
                Optional.empty()));
        return overflow.isEmpty() ? Result.CHANGED : Result.CHANGED_WITH_STASH;
    }

    private void removeTaggedItems(Player player, ClassId previous) {
        TaggedClassItemRemoval.remove(player, item ->
                classes.itemTagger().identify(item)
                        .filter(id -> id.classId().equals(previous)).isPresent());
    }

    private static void placeInventory(
            Player player,
            ItemStack item,
            List<ItemStack> overflow
    ) {
        int empty = player.getInventory().firstEmpty();
        if (empty >= 0) {
            player.getInventory().setItem(empty, item);
        } else {
            overflow.add(item);
        }
    }

    private static boolean placeEquipmentIfEmpty(
            Player player,
            EquipmentPosition equipment,
            ItemStack item
    ) {
        ItemStack existing = switch (equipment.slot()) {
            case HEAD -> player.getInventory().getHelmet();
            case CHEST -> player.getInventory().getChestplate();
            case LEGS -> player.getInventory().getLeggings();
            case FEET -> player.getInventory().getBoots();
            case OFF_HAND -> player.getInventory().getItemInOffHand();
        };
        if (!empty(existing)) {
            return false;
        }
        switch (equipment.slot()) {
            case HEAD -> player.getInventory().setHelmet(item);
            case CHEST -> player.getInventory().setChestplate(item);
            case LEGS -> player.getInventory().setLeggings(item);
            case FEET -> player.getInventory().setBoots(item);
            case OFF_HAND -> player.getInventory().setItemInOffHand(item);
        }
        return true;
    }

    private static boolean empty(ItemStack item) {
        return item == null || item.getType().isAir();
    }

    private static List<ItemStack> playerItems(Player player) {
        List<ItemStack> items = new ArrayList<>();
        java.util.Collections.addAll(items, player.getInventory().getStorageContents());
        java.util.Collections.addAll(items, player.getInventory().getArmorContents());
        items.add(player.getInventory().getItemInOffHand());
        return items;
    }

    public enum Result {
        SAME_CLASS,
        CHANGED,
        CHANGED_WITH_STASH
    }
}
