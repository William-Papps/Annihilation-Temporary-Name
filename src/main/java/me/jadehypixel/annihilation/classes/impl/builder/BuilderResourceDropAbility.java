package me.jadehypixel.annihilation.classes.impl.builder;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

final class BuilderResourceDropAbility implements Listener {
    private static final String COOLDOWN_ID = "resource_drop";
    private static final int MENU_SIZE = 27;

    private final ClassEnvironment environment;
    private final BuilderSettings settings;
    private final ClassItemId resourceDropId;
    private final ClassItemDefinition delayingBlock;

    BuilderResourceDropAbility(
            ClassEnvironment environment,
            BuilderSettings settings,
            ClassItemId resourceDropId,
            ClassItemDefinition delayingBlock
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.resourceDropId = Objects.requireNonNull(resourceDropId, "resourceDropId");
        this.delayingBlock = Objects.requireNonNull(delayingBlock, "delayingBlock");
    }

    boolean open(Player player) {
        Player checkedPlayer = Objects.requireNonNull(player, "player");
        if (!environment.activeClassGuard().isActive(
                checkedPlayer, OfficialClassIds.BUILDER)) {
            return false;
        }
        Optional<TeamId> team = environment.teams().teamOf(checkedPlayer.getUniqueId());
        if (team.isEmpty()) {
            checkedPlayer.sendActionBar(Component.text(
                    "Join a team before requesting resources.", NamedTextColor.RED));
            return false;
        }
        CooldownKey key = cooldown(checkedPlayer.getUniqueId());
        if (!environment.cooldowns().isReady(key)) {
            environment.cooldownDisplay().show(
                    checkedPlayer, "Resource Drop", environment.cooldowns().remaining(key));
            return false;
        }

        Inventory inventory = environment.menus().openChest(
                checkedPlayer,
                new ResourceDropHolder(checkedPlayer.getUniqueId()),
                MENU_SIZE,
                Component.text("Resource Drop", NamedTextColor.GOLD));
        BuilderResourceDropTable.ResourceDrop drop = BuilderResourceDropTable.roll(
                environment.random(), settings, team.orElseThrow());
        int slot = 0;
        for (BuilderResourceDropTable.ResourceStack resource : drop.resources()) {
            int remaining = resource.amount();
            while (remaining > 0) {
                int amount = Math.min(resource.material().getMaxStackSize(), remaining);
                inventory.setItem(slot++, new ItemStack(resource.material(), amount));
                remaining -= amount;
            }
        }
        if (drop.delayingBlock()) {
            inventory.setItem(slot, environment.itemFactory().create(delayingBlock));
        }
        environment.cooldowns().start(key, settings.resourceDropCooldown());
        return true;
    }

    void onUnequip(UUID playerId) {
        Player player = environment.plugin().getServer().getPlayer(playerId);
        Inventory top = player == null ? null : player.getOpenInventory().getTopInventory();
        if (top != null
                && top.getHolder() instanceof ResourceDropHolder holder
                && holder.ownerId().equals(playerId)) {
            player.closeInventory();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onResourceDrop(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || !environment.itemTagger().is(event.getItem(), resourceDropId)) {
            return;
        }
        event.setCancelled(true);
        open(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof ResourceDropHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)
                || !player.getUniqueId().equals(holder.ownerId())) {
            event.setCancelled(true);
            return;
        }
        Inventory top = event.getView().getTopInventory();
        if (event.getClickedInventory() != top) {
            if (event.isShiftClick()
                    || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
                event.setCancelled(true);
            }
            return;
        }
        InventoryAction action = event.getAction();
        boolean taking = action == InventoryAction.PICKUP_ALL
                || action == InventoryAction.PICKUP_HALF
                || action == InventoryAction.PICKUP_ONE
                || action == InventoryAction.PICKUP_SOME
                || action == InventoryAction.MOVE_TO_OTHER_INVENTORY;
        if (!taking) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMenuDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof ResourceDropHolder)) {
            return;
        }
        int topSize = event.getView().getTopInventory().getSize();
        if (event.getRawSlots().stream().anyMatch(slot -> slot < topSize)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMenuClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof ResourceDropHolder) {
            event.getInventory().clear();
        }
    }

    private static CooldownKey cooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.BUILDER,
                COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private record ResourceDropHolder(UUID ownerId) implements InventoryHolder {
        private ResourceDropHolder {
            Objects.requireNonNull(ownerId, "ownerId");
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
