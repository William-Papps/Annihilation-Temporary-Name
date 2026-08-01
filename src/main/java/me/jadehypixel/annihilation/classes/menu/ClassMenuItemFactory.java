package me.jadehypixel.annihilation.classes.menu;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.ClassMetadata;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Builds the player-facing class-selector and account-shop entries.
 *
 * <p>The persistent class ID is deliberately independent of the display
 * material. A locked shop entry can therefore use a barrier without changing
 * the purchase action that its inventory click resolves.</p>
 */
public final class ClassMenuItemFactory {
    private final NamespacedKey classIdKey;

    public ClassMenuItemFactory(NamespacedKey classIdKey) {
        this.classIdKey = Objects.requireNonNull(classIdKey, "classIdKey");
    }

    public ItemStack selectionEntry(ClassMetadata metadata, NamedTextColor nameColor) {
        return create(metadata, classIcon(metadata), nameColor, List.of());
    }

    public ItemStack preferenceEntry(ClassMetadata metadata, NamedTextColor nameColor) {
        return create(metadata, classIcon(metadata), nameColor,
                List.of(line("Click to edit spawn layout", NamedTextColor.YELLOW)));
    }

    public ItemStack shopEntry(
            ClassMetadata metadata,
            boolean permanentlyOwned,
            boolean currentlyAvailable,
            int purchaseCost
    ) {
        if (permanentlyOwned) {
            return create(metadata, classIcon(metadata), NamedTextColor.GREEN,
                    List.of(line("Owned", NamedTextColor.GREEN)));
        }

        List<Component> status = new ArrayList<>();
        if (currentlyAvailable) {
            status.add(line("Available for this game", NamedTextColor.AQUA));
            status.add(line("Not permanently owned", NamedTextColor.RED));
        } else {
            status.add(line("Locked", NamedTextColor.RED));
        }
        status.add(line("Cost: " + purchaseCost + " XP", NamedTextColor.YELLOW));
        status.add(line("Click to purchase", NamedTextColor.YELLOW));
        return create(metadata, Material.BARRIER, NamedTextColor.RED, status);
    }

    private ItemStack create(
            ClassMetadata metadata,
            Material material,
            NamedTextColor nameColor,
            List<Component> status
    ) {
        ClassMetadata checked = Objects.requireNonNull(metadata, "metadata");
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(line(checked.displayName(), nameColor));

        List<Component> lore = new ArrayList<>();
        lore.add(line(checked.shortDescription(), NamedTextColor.AQUA));
        lore.add(Component.empty());
        checked.description().forEach(description -> lore.add(line(description, NamedTextColor.AQUA)));
        if (!status.isEmpty()) {
            lore.add(Component.empty());
            lore.addAll(status);
        }
        meta.lore(lore);
        meta.getPersistentDataContainer().set(classIdKey, PersistentDataType.STRING, checked.id().value());
        item.setItemMeta(meta);
        return item;
    }

    private Material classIcon(ClassMetadata metadata) {
        Material material = Material.matchMaterial(metadata.iconKey());
        return material == null ? Material.PAPER : material;
    }

    private Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
