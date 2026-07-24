package me.jadehypixel.annihilation.classes.impl.alchemist;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionType;
import org.bukkit.util.BoundingBox;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

final class AlchemistEnhancedBrewing implements Listener {
    private final ClassEnvironment environment;
    private final AlchemistSettings settings;
    private final NamespacedKey cauldronDropOwnerKey;

    AlchemistEnhancedBrewing(ClassEnvironment environment, AlchemistSettings settings) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.cauldronDropOwnerKey = new NamespacedKey(
                environment.plugin(), "alchemist_cauldron_drop_owner");
    }

    void onUnequip(UUID playerId) {
        Player player = environment.plugin().getServer().getPlayer(playerId);
        if (player != null) {
            removeEnhancedPotions(player.getInventory());
            if (enhancedRecipe(player.getItemOnCursor()).isPresent()) {
                player.setItemOnCursor(null);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCauldronInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getClickedBlock() == null
                || !isCauldron(event.getClickedBlock())
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.ALCHEMIST)) {
            return;
        }

        Player player = event.getPlayer();
        Block cauldron = event.getClickedBlock();
        if (player.isSneaking()
                && (event.getAction() == Action.LEFT_CLICK_BLOCK
                || event.getAction() == Action.RIGHT_CLICK_BLOCK)) {
            List<Item> retrieved = retrieveOwnItems(player, cauldron);
            if (!retrieved.isEmpty()) {
                event.setCancelled(true);
                player.sendActionBar(Component.text(
                        "Retrieved " + retrieved.size() + " cauldron item(s).",
                        NamedTextColor.GREEN));
            }
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        List<Item> entities = itemsInside(cauldron);
        if (entities.isEmpty()) {
            return;
        }
        event.setCancelled(true);
        brew(player, cauldron, entities);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (enhancedRecipe(event.getItemDrop().getItemStack()).isPresent()) {
            event.getItemDrop().remove();
            return;
        }
        if (environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.ALCHEMIST)) {
            event.getItemDrop().getPersistentDataContainer().set(
                    cauldronDropOwnerKey,
                    PersistentDataType.STRING,
                    event.getPlayer().getUniqueId().toString());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAttemptPickup(PlayerAttemptPickupItemEvent event) {
        Item item = event.getItem();
        if (!isInsideCauldron(item)) {
            return;
        }
        UUID ownerId = cauldronDropOwner(item).orElse(null);
        if (ownerId == null) {
            return;
        }

        Player picker = event.getPlayer();
        if (picker.getUniqueId().equals(ownerId)) {
            if (!picker.isSneaking()) {
                event.setCancelled(true);
                event.setFlyAtPlayer(false);
            }
            return;
        }
        if (!environment.teams().areEnemies(picker.getUniqueId(), ownerId)) {
            event.setCancelled(true);
            event.setFlyAtPlayer(false);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        if (enhancedRecipe(event.getItem()).isPresent()
                && !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.ALCHEMIST)) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text(
                    "Enhanced potions are class-bound to Alchemist.",
                    NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPotionLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof ThrownPotion potion)
                || enhancedRecipe(potion.getItem()).isEmpty()) {
            return;
        }
        if (!(potion.getShooter() instanceof Player player)
                || !environment.activeClassGuard().isActive(
                player, OfficialClassIds.ALCHEMIST)) {
            event.setCancelled(true);
            if (potion.getShooter() instanceof Player player) {
                player.sendActionBar(Component.text(
                        "Enhanced potions are class-bound to Alchemist.",
                        NamedTextColor.RED));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEnhancedSplash(PotionSplashEvent event) {
        AlchemistPotionRecipe recipe = enhancedRecipe(
                event.getPotion().getItem()).orElse(null);
        if (recipe == null
                || recipe.enhancedAmplifier() == recipe.sharedSplashAmplifier()
                || !(event.getPotion().getShooter() instanceof Player thrower)
                || !event.getAffectedEntities().contains(thrower)) {
            return;
        }

        double intensity = event.getIntensity(thrower);
        if (intensity <= 0.0D) {
            return;
        }
        event.setIntensity(thrower, 0.0D);
        int durationTicks = scaledSplashDuration(
                ticks(recipe.duration(settings.potionDurations())), intensity);
        environment.scheduler().runLater(0L, () -> {
            if (!event.isCancelled() && thrower.isOnline() && !thrower.isDead()) {
                thrower.addPotionEffect(new PotionEffect(
                        recipe.effectType(),
                        durationTicks,
                        recipe.enhancedAmplifier(),
                        false,
                        true,
                        true));
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        event.getDrops().removeIf(item -> enhancedRecipe(item).isPresent());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (top.getType() == InventoryType.CRAFTING
                || top.getType() == InventoryType.PLAYER) {
            return;
        }

        boolean clickedTop = event.getClickedInventory() == top;
        if (!clickedTop) {
            if (event.isShiftClick() && enhancedRecipe(event.getCurrentItem()).isPresent()) {
                event.setCancelled(true);
            }
            return;
        }

        boolean insertingCursor = enhancedRecipe(event.getCursor()).isPresent()
                && isPlaceAction(event.getAction());
        boolean insertingHotbar = event.getHotbarButton() >= 0
                && enhancedRecipe(event.getWhoClicked().getInventory().getItem(
                event.getHotbarButton())).isPresent();
        if (insertingCursor || insertingHotbar) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (enhancedRecipe(event.getOldCursor()).isEmpty()) {
            return;
        }
        int topSize = event.getView().getTopInventory().getSize();
        if (event.getRawSlots().stream().anyMatch(slot -> slot < topSize)) {
            event.setCancelled(true);
        }
    }

    private void brew(Player player, Block cauldron, List<Item> entities) {
        if (cauldron.getType() != Material.WATER_CAULDRON
                || !(cauldron.getBlockData() instanceof Levelled water)
                || water.getLevel() != water.getMaximumLevel()) {
            player.sendActionBar(Component.text(
                    "Enhanced brewing requires a full water cauldron.",
                    NamedTextColor.RED));
            return;
        }
        if (player.getInventory().firstEmpty() < 0) {
            player.sendActionBar(Component.text(
                    "Make room for the Enhanced Potion first.",
                    NamedTextColor.RED));
            return;
        }

        List<ItemStack> stacks = entities.stream().map(Item::getItemStack).toList();
        AlchemistCauldronMatcher.Match match =
                AlchemistCauldronMatcher.find(stacks).orElse(null);
        if (match == null) {
            player.sendActionBar(Component.text(
                    "Use a dusted potion and its matching ingredient.",
                    NamedTextColor.RED));
            return;
        }

        ItemStack result = createEnhancedPotion(match.recipe(), match.splash(), true);
        consumeOne(entities.get(match.potionIndex()));
        consumeOne(entities.get(match.ingredientIndex()));
        match.gunpowderIndex().ifPresent(index -> consumeOne(entities.get(index)));
        consumeWater(cauldron, water);
        HashMap<Integer, ItemStack> leftovers = player.getInventory().addItem(result);
        if (!leftovers.isEmpty()) {
            throw new IllegalStateException("Validated Alchemist potion output did not fit inventory");
        }
        player.sendActionBar(Component.text(
                "Brewed Enhanced " + match.recipe().displayName()
                        + (match.splash() ? " Splash Potion." : " Potion."),
                NamedTextColor.LIGHT_PURPLE));
    }

    ItemStack createEnhancedPotion(
            AlchemistPotionRecipe recipe,
            boolean splash,
            boolean tagged
    ) {
        ItemStack item = new ItemStack(splash ? Material.SPLASH_POTION : Material.POTION);
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        meta.setBasePotionType(PotionType.AWKWARD);
        int amplifier = splash
                ? recipe.sharedSplashAmplifier() : recipe.enhancedAmplifier();
        meta.addCustomEffect(new PotionEffect(
                recipe.effectType(),
                ticks(recipe.duration(settings.potionDurations())),
                amplifier,
                false,
                true,
                true), true);
        meta.displayName(Component.text(
                        "Enhanced " + (splash ? "Splash " : "") + "Potion of "
                                + recipe.displayName() + " "
                                + romanLevel(recipe.enhancedAmplifier() + 1),
                        NamedTextColor.LIGHT_PURPLE)
                .decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        lore.add(lore("Class-bound to Alchemist"));
        lore.add(lore("Soulbound"));
        if (splash && recipe.enhancedAmplifier() > recipe.sharedSplashAmplifier()) {
            lore.add(lore("Thrower: " + romanLevel(recipe.enhancedAmplifier() + 1)
                    + " | Everyone else: "
                    + romanLevel(recipe.sharedSplashAmplifier() + 1)));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
        return tagged ? environment.itemTagger().tag(item, recipe.itemId()) : item;
    }

    private List<Item> retrieveOwnItems(Player player, Block cauldron) {
        List<Item> retrieved = new ArrayList<>();
        for (Item item : itemsInside(cauldron)) {
            if (!cauldronDropOwner(item).filter(player.getUniqueId()::equals).isPresent()) {
                continue;
            }
            HashMap<Integer, ItemStack> leftovers =
                    player.getInventory().addItem(item.getItemStack().clone());
            if (leftovers.isEmpty()) {
                item.remove();
                retrieved.add(item);
            } else {
                item.setItemStack(leftovers.values().iterator().next());
            }
        }
        return retrieved;
    }

    private List<Item> itemsInside(Block cauldron) {
        double x = cauldron.getX();
        double y = cauldron.getY();
        double z = cauldron.getZ();
        BoundingBox search = new BoundingBox(
                x - 0.1D, y, z - 0.1D,
                x + 1.1D, y + 1.75D, z + 1.1D);
        return cauldron.getWorld().getNearbyEntities(search).stream()
                .filter(Item.class::isInstance)
                .map(Item.class::cast)
                .filter(this::isInsideCauldron)
                .toList();
    }

    private boolean isInsideCauldron(Item item) {
        Block at = item.getLocation().getBlock();
        return isCauldron(at) || isCauldron(at.getRelative(0, -1, 0));
    }

    private Optional<UUID> cauldronDropOwner(Item item) {
        String raw = item.getPersistentDataContainer().get(
                cauldronDropOwnerKey, PersistentDataType.STRING);
        if (raw == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(raw));
        } catch (IllegalArgumentException invalidStoredUuid) {
            return Optional.empty();
        }
    }

    private Optional<AlchemistPotionRecipe> enhancedRecipe(ItemStack item) {
        ClassItemId id = environment.itemTagger().identify(item).orElse(null);
        return AlchemistPotionRecipe.fromItemId(id);
    }

    private static void consumeOne(Item entity) {
        ItemStack stack = entity.getItemStack();
        if (stack.getAmount() <= 1) {
            entity.remove();
            return;
        }
        stack.setAmount(stack.getAmount() - 1);
        entity.setItemStack(stack);
    }

    private void consumeWater(Block cauldron, Levelled water) {
        int remaining = water.getLevel() - settings.cauldronWaterLevelsConsumed();
        if (remaining <= 0) {
            cauldron.setType(Material.CAULDRON, false);
            return;
        }
        water.setLevel(remaining);
        cauldron.setBlockData(water, false);
    }

    private void removeEnhancedPotions(org.bukkit.inventory.PlayerInventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (enhancedRecipe(inventory.getItem(slot)).isPresent()) {
                inventory.setItem(slot, null);
            }
        }
    }

    private static boolean isPlaceAction(InventoryAction action) {
        return action == InventoryAction.PLACE_ALL
                || action == InventoryAction.PLACE_ONE
                || action == InventoryAction.PLACE_SOME
                || action == InventoryAction.SWAP_WITH_CURSOR;
    }

    static int scaledSplashDuration(int fullDurationTicks, double intensity) {
        if (fullDurationTicks <= 0) {
            throw new IllegalArgumentException("fullDurationTicks must be positive");
        }
        if (!Double.isFinite(intensity) || intensity < 0.0D || intensity > 1.0D) {
            throw new IllegalArgumentException("intensity must be between 0 and 1");
        }
        return Math.max(1, (int) (fullDurationTicks * intensity + 0.5D));
    }

    private static int ticks(Duration duration) {
        return Math.toIntExact(duration.toMillis() / 50L);
    }

    private static boolean isCauldron(Block block) {
        return block.getType() == Material.CAULDRON
                || block.getType() == Material.WATER_CAULDRON;
    }

    private static Component lore(String text) {
        return Component.text(text, NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false);
    }

    private static String romanLevel(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> Integer.toString(level);
        };
    }
}
