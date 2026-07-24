package me.jadehypixel.annihilation.classes.item;

import org.bukkit.Color;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.Map;
import java.util.Objects;

public final class BukkitLoadoutApplicator {
    private final ClassItemFactory itemFactory;
    private final LoadoutLayoutResolver layoutResolver;

    public BukkitLoadoutApplicator(ClassItemFactory itemFactory) {
        this(itemFactory, new LoadoutLayoutResolver());
    }

    BukkitLoadoutApplicator(ClassItemFactory itemFactory, LoadoutLayoutResolver layoutResolver) {
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory");
        this.layoutResolver = Objects.requireNonNull(layoutResolver, "layoutResolver");
    }

    public void apply(
            Player player,
            ClassLoadout loadout,
            Map<Integer, String> savedLayout,
            Color teamArmorColor
    ) {
        Player checkedPlayer = Objects.requireNonNull(player, "player");
        ClassLoadout checkedLoadout = Objects.requireNonNull(loadout, "loadout");
        Color checkedColor = Objects.requireNonNull(teamArmorColor, "teamArmorColor");
        checkedPlayer.getInventory().clear();
        checkedPlayer.getInventory().setArmorContents(new ItemStack[0]);
        checkedPlayer.getInventory().setItemInOffHand(null);

        layoutResolver.resolve(checkedLoadout, savedLayout).forEach((slot, entry) -> {
            checkedPlayer.getInventory().setItem(slot, itemFactory.create(entry.item()));
            ItemStack inserted = checkedPlayer.getInventory().getItem(slot);
            if (inserted != null) {
                itemFactory.decorate(inserted);
            }
        });

        for (LoadoutEntry entry : checkedLoadout.entries()) {
            if (!(entry.defaultPosition() instanceof EquipmentPosition equipment)) {
                continue;
            }
            ItemStack item = itemFactory.create(entry.item());
            if (item.getItemMeta() instanceof LeatherArmorMeta leatherMeta) {
                leatherMeta.setColor(checkedColor);
                item.setItemMeta(leatherMeta);
            }
            switch (equipment.slot()) {
                case HEAD -> checkedPlayer.getInventory().setHelmet(item);
                case CHEST -> checkedPlayer.getInventory().setChestplate(item);
                case LEGS -> checkedPlayer.getInventory().setLeggings(item);
                case FEET -> checkedPlayer.getInventory().setBoots(item);
                case OFF_HAND -> checkedPlayer.getInventory().setItemInOffHand(item);
            }
            ItemStack inserted = switch (equipment.slot()) {
                case HEAD -> checkedPlayer.getInventory().getHelmet();
                case CHEST -> checkedPlayer.getInventory().getChestplate();
                case LEGS -> checkedPlayer.getInventory().getLeggings();
                case FEET -> checkedPlayer.getInventory().getBoots();
                case OFF_HAND -> checkedPlayer.getInventory().getItemInOffHand();
            };
            if (inserted != null) {
                itemFactory.decorate(inserted);
            }
        }
    }
}
