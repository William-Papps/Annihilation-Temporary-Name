package me.jadehypixel.annihilation.visibility;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Viewer-only equipment concealment. The owner's real inventory is never moved or replaced.
 */
public final class ConcealedEquipmentSession {
    private static final ItemStack AIR = new ItemStack(Material.AIR);
    private static final List<EquipmentSlot> ARMOR_AND_OFF_HAND = List.of(
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET,
            EquipmentSlot.OFF_HAND);

    private final Player player;
    private final List<EquipmentSlot> hiddenSlots;
    private final Predicate<Player> hiddenFrom;
    private boolean closed;

    private ConcealedEquipmentSession(
            Player player,
            boolean hideMainHand,
            Predicate<Player> hiddenFrom
    ) {
        this.player = Objects.requireNonNull(player, "player");
        this.hiddenFrom = Objects.requireNonNull(hiddenFrom, "hiddenFrom");
        hiddenSlots = new ArrayList<>(ARMOR_AND_OFF_HAND);
        if (hideMainHand) {
            hiddenSlots.add(EquipmentSlot.HAND);
        }
        audit();
    }

    public static ConcealedEquipmentSession begin(Player player) {
        return new ConcealedEquipmentSession(
                player, false, viewer -> !viewer.getUniqueId().equals(player.getUniqueId()));
    }

    public static ConcealedEquipmentSession beginIncludingMainHand(Player player) {
        return new ConcealedEquipmentSession(
                player, true, viewer -> !viewer.getUniqueId().equals(player.getUniqueId()));
    }

    public static ConcealedEquipmentSession beginIncludingMainHand(
            Player player,
            Predicate<Player> hiddenFrom
    ) {
        return new ConcealedEquipmentSession(player, true, hiddenFrom);
    }

    /** Reasserts empty equipment for every applicable viewer. */
    public void audit() {
        if (closed) {
            return;
        }
        Map<EquipmentSlot, ItemStack> empty = new EnumMap<>(EquipmentSlot.class);
        hiddenSlots.forEach(slot -> empty.put(slot, AIR));
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(player) || !hiddenFrom.test(viewer)) {
                continue;
            }
            send(viewer, empty);
        }
    }

    /** Restores the owner's current real equipment to every viewer. */
    public void restore() {
        if (closed) {
            return;
        }
        closed = true;
        Map<EquipmentSlot, ItemStack> actual = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : hiddenSlots) {
            ItemStack item = player.getEquipment() == null
                    ? null : player.getEquipment().getItem(slot);
            actual.put(slot, item == null ? AIR : item.clone());
        }
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(player) || !hiddenFrom.test(viewer)) {
                continue;
            }
            send(viewer, actual);
        }
    }

    /** No physical items were removed, so death handling has nothing to reinsert. */
    public List<ItemStack> releaseForDeath() {
        if (closed) {
            return List.of();
        }
        restore();
        return List.of();
    }

    public boolean isClosed() {
        return closed;
    }

    private void send(Player viewer, Map<EquipmentSlot, ItemStack> equipment) {
        try {
            viewer.sendEquipmentChange(player, equipment);
        } catch (RuntimeException unsupportedTestServer) {
            // Mock servers may not implement viewer-specific equipment packets. Production Paper does.
        }
    }
}
