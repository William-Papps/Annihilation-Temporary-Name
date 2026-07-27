package me.jadehypixel.annihilation.boss.loot;

import me.jadehypixel.annihilation.boss.BossType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Read-only loot browser and locked, virtual-copy admin editor. */
public final class BossLootGuiController implements TabExecutor, Listener {
    private static final int CONTENT_SIZE = 45;
    private static final int SAVE_SLOT = 52;
    private static final int CANCEL_SLOT = 53;
    private final Function<BossType, List<ItemStack>> templates;
    private final BiConsumer<BossType, List<ItemStack>> replace;
    private final String commandName;
    private final String permission;
    private final String noun;
    private final Set<BossType> editing = EnumSet.noneOf(BossType.class);

    public BossLootGuiController(BossLootRepository repository) {
        BossLootRepository checked = Objects.requireNonNull(repository, "repository");
        this.templates = type -> checked.entries(type).stream()
                .map(BossLootEntry::template).toList();
        this.replace = checked::replace;
        this.commandName = "bossloot";
        this.permission = "annihilation.admin.bossloot";
        this.noun = "Legendary Loot";
    }

    public BossLootGuiController(BossBuffLootRepository repository) {
        BossBuffLootRepository checked = Objects.requireNonNull(repository, "repository");
        this.templates = type -> checked.entries(type).stream()
                .map(BossBuffLootEntry::template)
                .flatMap(java.util.Optional::stream)
                .toList();
        this.replace = checked::replace;
        this.commandName = "bossbuffloot";
        this.permission = "annihilation.admin.bossbuffloot";
        this.noun = "Boss Buff Loot";
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players can open boss loot.",
                    NamedTextColor.RED));
            return true;
        }
        if (args.length == 0) {
            openSelector(player);
            return true;
        }
        boolean edit = args.length == 2 && args[0].equalsIgnoreCase("edit");
        String requested = edit ? args[1] : args[0];
        BossType type = BossType.parse(requested).orElse(null);
        if (type == null || (!edit && args.length != 1)) {
            player.sendMessage(Component.text(
                    "Use /" + commandName
                            + " [firwen|snowy|wither] or /" + commandName
                            + " edit <boss>.",
                    NamedTextColor.YELLOW));
            return true;
        }
        if (edit) {
            if (!player.hasPermission(permission)) {
                player.sendMessage(Component.text("You do not have permission.",
                        NamedTextColor.RED));
                return true;
            }
            openEditor(player, type);
        } else {
            openViewer(player, type);
        }
        return true;
    }

    private void openSelector(Player player) {
        Inventory inventory = Bukkit.createInventory(
                new Holder(player.getUniqueId(), null, Mode.SELECTOR),
                9, Component.text(noun, NamedTextColor.GOLD));
        int slot = 2;
        for (BossType type : BossType.values()) {
            ItemStack item = new ItemStack(type == BossType.WITHER
                    ? Material.WITHER_SKELETON_SKULL : Material.IRON_BLOCK);
            ItemMeta meta = item.getItemMeta();
            meta.displayName(Component.text(type.displayName(), NamedTextColor.LIGHT_PURPLE));
            meta.lore(List.of(Component.text(
                    templates.apply(type).size() + " configured entries",
                    NamedTextColor.GRAY)));
            item.setItemMeta(meta);
            inventory.setItem(slot, item);
            slot += 2;
        }
        player.openInventory(inventory);
    }

    private void openViewer(Player player, BossType type) {
        Inventory inventory = Bukkit.createInventory(
                new Holder(player.getUniqueId(), type, Mode.VIEW),
                54, Component.text(type.displayName() + " " + noun,
                        NamedTextColor.LIGHT_PURPLE));
        int slot = 0;
        for (ItemStack template : templates.apply(type)) {
            if (slot >= CONTENT_SIZE) {
                break;
            }
            inventory.setItem(slot++, template.clone());
        }
        player.openInventory(inventory);
    }

    private void openEditor(Player player, BossType type) {
        if (!editing.add(type)) {
            player.sendMessage(Component.text(
                    "That loot pool is already being edited.", NamedTextColor.RED));
            return;
        }
        Inventory inventory = Bukkit.createInventory(
                new Holder(player.getUniqueId(), type, Mode.EDIT),
                54, Component.text("Edit " + type.displayName() + " Loot",
                        NamedTextColor.GOLD));
        int slot = 0;
        for (ItemStack template : templates.apply(type)) {
            if (slot >= CONTENT_SIZE) {
                break;
            }
            inventory.setItem(slot++, template.clone());
        }
        inventory.setItem(SAVE_SLOT, button(Material.LIME_DYE, "Save Pool",
                NamedTextColor.GREEN));
        inventory.setItem(CANCEL_SLOT, button(Material.RED_DYE, "Cancel",
                NamedTextColor.RED));
        player.openInventory(inventory);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Holder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || !holder.owner().equals(player.getUniqueId())) {
            return;
        }
        int raw = event.getRawSlot();
        if (holder.mode() == Mode.SELECTOR && raw >= 0 && raw < 9) {
            BossType type = switch (raw) {
                case 2 -> BossType.FIRWEN;
                case 4 -> BossType.SNOWY;
                case 6 -> BossType.WITHER;
                default -> null;
            };
            if (type != null) {
                openViewer(player, type);
            }
            return;
        }
        if (holder.mode() != Mode.EDIT) {
            return;
        }
        if (raw == SAVE_SLOT) {
            List<ItemStack> items = new ArrayList<>();
            for (int slot = 0; slot < CONTENT_SIZE; slot++) {
                ItemStack item = event.getView().getTopInventory().getItem(slot);
                if (item != null && !item.getType().isAir()) {
                    items.add(item.clone());
                }
            }
            replace.accept(holder.type(), items);
            editing.remove(holder.type());
            player.closeInventory();
            player.sendMessage(Component.text(noun + " pool saved.",
                    NamedTextColor.GREEN));
            return;
        }
        if (raw == CANCEL_SLOT) {
            editing.remove(holder.type());
            player.closeInventory();
            player.sendMessage(Component.text(noun + " edit cancelled.",
                    NamedTextColor.YELLOW));
            return;
        }
        if (raw >= 0 && raw < CONTENT_SIZE) {
            event.getView().getTopInventory().setItem(raw, null);
            return;
        }
        int topSize = event.getView().getTopInventory().getSize();
        if (raw >= topSize) {
            ItemStack source = event.getCurrentItem();
            if (source == null || source.getType().isAir()) {
                return;
            }
            int empty = firstEmptyContent(event.getView().getTopInventory());
            if (empty < 0) {
                player.sendMessage(Component.text("The editor is full.",
                        NamedTextColor.RED));
                return;
            }
            event.getView().getTopInventory().setItem(empty, source.clone());
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof Holder holder
                && holder.mode() == Mode.EDIT) {
            editing.remove(holder.type());
        }
    }

    private static int firstEmptyContent(Inventory inventory) {
        for (int slot = 0; slot < CONTENT_SIZE; slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item == null || item.getType().isAir()) {
                return slot;
            }
        }
        return -1;
    }

    private static ItemStack button(
            Material material,
            String name,
            NamedTextColor color
    ) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, color));
        item.setItemMeta(meta);
        return item;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (args.length == 1) {
            List<String> values = new ArrayList<>(List.of("firwen", "snowy", "wither"));
            if (sender.hasPermission(permission)) {
                values.add("edit");
            }
            return values;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("edit")
                && sender.hasPermission(permission)) {
            return List.of("firwen", "snowy", "wither");
        }
        return List.of();
    }

    private enum Mode {
        SELECTOR,
        VIEW,
        EDIT
    }

    private record Holder(UUID owner, BossType type, Mode mode)
            implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            throw new UnsupportedOperationException("GUI holder has no standalone inventory");
        }
    }
}
