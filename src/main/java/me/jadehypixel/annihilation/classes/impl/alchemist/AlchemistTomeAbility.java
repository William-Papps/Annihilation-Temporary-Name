package me.jadehypixel.annihilation.classes.impl.alchemist;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.game.GamePhase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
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
import org.bukkit.inventory.meta.PotionMeta;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

final class AlchemistTomeAbility implements Listener {
    private static final String COOLDOWN_ID = "tome";
    private static final int MENU_SIZE = 9;
    private static final List<Integer> REWARD_SLOTS = List.of(3, 4, 5);

    private final ClassEnvironment environment;
    private final AlchemistSettings settings;
    private final ClassItemId tomeId;

    AlchemistTomeAbility(
            ClassEnvironment environment,
            AlchemistSettings settings,
            ClassItemId tomeId
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.tomeId = Objects.requireNonNull(tomeId, "tomeId");
    }

    void onUnequip(UUID playerId) {
        Player player = environment.plugin().getServer().getPlayer(playerId);
        Inventory top = player == null ? null : player.getOpenInventory().getTopInventory();
        if (top != null && top.getHolder() instanceof AlchemistMenuHolder holder
                && holder.ownerId.equals(playerId)) {
            player.closeInventory();
        }
    }

    void onRoundEnd() {
        for (Player player : environment.plugin().getServer().getOnlinePlayers()) {
            Inventory top = player.getOpenInventory().getTopInventory();
            if (top != null && top.getHolder() instanceof AlchemistMenuHolder) {
                player.closeInventory();
            }
        }
        environment.cooldowns().clear(OfficialClassIds.ALCHEMIST);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTomeInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.ALCHEMIST)
                || !environment.itemTagger().is(event.getItem(), tomeId)) {
            return;
        }

        Action action = event.getAction();
        if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
            event.setCancelled(true);
            openRewards(event.getPlayer());
        } else if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            event.setCancelled(true);
            openGuide(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof AlchemistMenuHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)
                || !player.getUniqueId().equals(holder.ownerId)) {
            event.setCancelled(true);
            return;
        }
        if (holder.mode == MenuMode.GUIDE) {
            event.setCancelled(true);
            return;
        }

        Inventory top = event.getView().getTopInventory();
        boolean clickedTop = event.getClickedInventory() == top;
        if (!clickedTop) {
            if (event.isShiftClick()
                    || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
                event.setCancelled(true);
            }
            return;
        }

        InventoryAction action = event.getAction();
        boolean takingReward = action == InventoryAction.PICKUP_ALL
                || action == InventoryAction.PICKUP_HALF
                || action == InventoryAction.PICKUP_ONE
                || action == InventoryAction.PICKUP_SOME
                || action == InventoryAction.MOVE_TO_OTHER_INVENTORY;
        if (!takingReward) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMenuDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof AlchemistMenuHolder)) {
            return;
        }
        int topSize = event.getView().getTopInventory().getSize();
        if (event.getRawSlots().stream().anyMatch(slot -> slot < topSize)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMenuClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof AlchemistMenuHolder) {
            // Unclaimed Tome rewards intentionally disappear with the temporary inventory.
            event.getInventory().clear();
        }
    }

    private void openRewards(Player player) {
        CooldownKey key = cooldownKey(player.getUniqueId());
        if (!environment.cooldowns().isReady(key)) {
            environment.cooldownDisplay().show(
                    player, "Alchemist's Tome", environment.cooldowns().remaining(key));
            return;
        }

        Inventory inventory = environment.menus().openChest(
                player,
                new AlchemistMenuHolder(player.getUniqueId(), MenuMode.REWARDS),
                MENU_SIZE,
                Component.text("Alchemist's Tome", NamedTextColor.DARK_PURPLE));
        boolean phaseFour = environment.phase(player.getUniqueId())
                .orElse(GamePhase.PHASE_1)
                .isAtLeast(GamePhase.PHASE_4);
        int rewardCount = environment.random().betweenInclusive(
                settings.tomeMinimumRewards(), settings.tomeMaximumRewards());
        for (int index = 0; index < rewardCount; index++) {
            Material reward = AlchemistTomeTable.roll(
                    environment.random(), settings.tomeWeights(), phaseFour);
            int slot = index < REWARD_SLOTS.size() ? REWARD_SLOTS.get(index) : index;
            inventory.setItem(slot, new ItemStack(reward));
        }
        environment.cooldowns().start(key, settings.tomeCooldown());
    }

    private void openGuide(Player player) {
        Inventory inventory = environment.menus().openChest(
                player,
                new AlchemistMenuHolder(player.getUniqueId(), MenuMode.GUIDE),
                MENU_SIZE,
                Component.text("Enhanced Potion Recipes", NamedTextColor.DARK_PURPLE));
        int slot = 1;
        for (AlchemistPotionRecipe recipe : AlchemistPotionRecipe.values()) {
            inventory.setItem(slot++, guideItem(recipe));
        }
    }

    private ItemStack guideItem(AlchemistPotionRecipe recipe) {
        ItemStack item = new ItemStack(Material.POTION);
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        meta.setBasePotionType(recipe.dustedInputs().getFirst());
        meta.displayName(Component.text(
                        "Enhanced " + recipe.displayName() + " "
                                + romanLevel(recipe.enhancedAmplifier() + 1),
                        NamedTextColor.LIGHT_PURPLE)
                .decoration(TextDecoration.ITALIC, false));
        String duration = readableDuration(recipe.duration(settings.potionDurations()));
        meta.lore(List.of(
                lore("Dusted " + recipe.displayName() + " Potion"),
                lore("+ " + readableMaterial(recipe.ingredient())),
                lore("+ Gunpowder for Splash"),
                lore("Duration: " + duration)));
        item.setItemMeta(meta);
        return item;
    }

    private static Component lore(String text) {
        return Component.text(text, NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false);
    }

    private static String readableMaterial(Material material) {
        String[] words = material.name().toLowerCase(java.util.Locale.ROOT).split("_");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (!result.isEmpty()) {
                result.append(' ');
            }
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }

    private static String readableDuration(Duration duration) {
        long seconds = duration.toSeconds();
        return "%d:%02d".formatted(seconds / 60L, seconds % 60L);
    }

    private static String romanLevel(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> Integer.toString(level);
        };
    }

    private static CooldownKey cooldownKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.ALCHEMIST,
                COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private enum MenuMode {
        REWARDS,
        GUIDE
    }

    private static final class AlchemistMenuHolder implements InventoryHolder {
        private final UUID ownerId;
        private final MenuMode mode;

        private AlchemistMenuHolder(UUID ownerId, MenuMode mode) {
            this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
            this.mode = Objects.requireNonNull(mode, "mode");
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
