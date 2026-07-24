package me.jadehypixel.annihilation.classes.impl.wizard;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class WizardSpellbookAbility implements Listener {
    private static final int MENU_SIZE = 9;

    private final ClassEnvironment environment;
    private final WizardCastAbility casts;
    private final ClassItemId wand;
    private final ClassItemId spellbook;
    private final Map<UUID, WizardSpell> selected = new java.util.HashMap<>();

    WizardSpellbookAbility(
            ClassEnvironment environment,
            WizardCastAbility casts,
            ClassItemId wand,
            ClassItemId spellbook
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.casts = Objects.requireNonNull(casts, "casts");
        this.wand = Objects.requireNonNull(wand, "wand");
        this.spellbook = Objects.requireNonNull(spellbook, "spellbook");
    }

    void equip(UUID playerId) {
        selected.putIfAbsent(Objects.requireNonNull(playerId, "playerId"), WizardSpell.INFERNO);
    }

    void unequip(Player player) {
        Inventory top = player.getOpenInventory().getTopInventory();
        if (top != null && top.getHolder() instanceof WizardSpellMenuHolder) {
            player.closeInventory();
        }
    }

    WizardSpell selected(UUID playerId) {
        return selected.getOrDefault(
                Objects.requireNonNull(playerId, "playerId"), WizardSpell.INFERNO);
    }

    void clear() {
        selected.clear();
        for (Player player : environment.plugin().getServer().getOnlinePlayers()) {
            unequip(player);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        if (event.useItemInHand() == Event.Result.DENY
                || event.getHand() != EquipmentSlot.HAND
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.WIZARD)) {
            return;
        }
        Action action = event.getAction();
        boolean leftClick = action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK;
        boolean rightClick = action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK;
        if (!leftClick && !rightClick) {
            return;
        }

        if (environment.itemTagger().is(event.getItem(), wand)) {
            event.setUseItemInHand(Event.Result.DENY);
            denyBlockInteraction(event, action);
            if (leftClick) {
                cycle(event.getPlayer());
            } else {
                casts.cast(event.getPlayer(), selected(event.getPlayer().getUniqueId()));
            }
            return;
        }
        if (rightClick && environment.itemTagger().is(event.getItem(), spellbook)) {
            event.setUseItemInHand(Event.Result.DENY);
            denyBlockInteraction(event, action);
            openMenu(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof WizardSpellMenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || !holder.viewerId().equals(player.getUniqueId())
                || event.getRawSlot() < 0
                || event.getRawSlot() >= top.getSize()) {
            return;
        }
        WizardSpell spell = WizardSpell.atMenuSlot(event.getRawSlot());
        if (spell != null) {
            choose(player, spell);
            player.closeInventory();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof WizardSpellMenuHolder) {
            event.setCancelled(true);
        }
    }

    private void cycle(Player player) {
        choose(player, selected(player.getUniqueId()).next());
    }

    private static void denyBlockInteraction(PlayerInteractEvent event, Action action) {
        if (action == Action.LEFT_CLICK_BLOCK || action == Action.RIGHT_CLICK_BLOCK) {
            event.setUseInteractedBlock(Event.Result.DENY);
        }
    }

    private void choose(Player player, WizardSpell spell) {
        selected.put(player.getUniqueId(), spell);
        player.sendActionBar(Component.text(
                "Selected " + spell.displayName() + ".", spell.color()));
    }

    private void openMenu(Player player) {
        Inventory inventory = environment.menus().openChest(
                player,
                new WizardSpellMenuHolder(player.getUniqueId()),
                MENU_SIZE,
                Component.text("Wizard Spellbook", NamedTextColor.DARK_PURPLE));
        populate(inventory, selected(player.getUniqueId()));
    }

    private static void populate(Inventory inventory, WizardSpell selectedSpell) {
        inventory.clear();
        for (WizardSpell spell : WizardSpell.values()) {
            ItemStack item = new ItemStack(spell.menuMaterial());
            ItemMeta meta = item.getItemMeta();
            meta.displayName(Component.text(spell.displayName(), spell.color())
                    .decoration(TextDecoration.ITALIC, false));
            ArrayList<Component> lore = new ArrayList<>();
            lore.add(Component.text("Click to select this spell.", NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            if (spell == selectedSpell) {
                lore.add(Component.text("Selected", NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false));
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
            meta.lore(lore);
            item.setItemMeta(meta);
            inventory.setItem(spell.menuSlot(), item);
        }
    }
}
