package me.jadehypixel.annihilation.classes.impl.tinkerer;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapelessRecipe;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Implements the current one-book plus one-item crafting-grid disenchantment. */
final class TinkererCraftingAbility implements Listener {
    private final ClassEnvironment environment;
    private final ClassItemId bookId;
    private final TinkererEnchantExtraction extraction;
    private final NamespacedKey recipeKey;

    TinkererCraftingAbility(ClassEnvironment environment, ClassItemId bookId) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.bookId = Objects.requireNonNull(bookId, "bookId");
        extraction = new TinkererEnchantExtraction(
                environment.plugin(), environment.itemTagger());
        recipeKey = new NamespacedKey(environment.plugin(), "tinkerer_disenchant");
        registerRecipe();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        ItemStack current = event.getInventory().getResult();
        if (current != null && current.getType() == Material.BOOKSHELF
                && containsTinkererBook(event.getInventory().getMatrix())) {
            event.getInventory().setResult(null);
            return;
        }
        if (!isExtractionRecipe(event.getRecipe())) {
            return;
        }

        Player player = event.getViewers().stream()
                .filter(Player.class::isInstance)
                .map(Player.class::cast)
                .findFirst()
                .orElse(null);
        ParsedCraft parsed = player == null ? null
                : parse(player, event.getInventory().getMatrix()).orElse(null);
        event.getInventory().setResult(
                parsed == null ? null : parsed.result().enchantedBook());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCraft(CraftItemEvent event) {
        if (event.isCancelled() || !isExtractionRecipe(event.getRecipe())
                || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        Optional<ParsedCraft> selected = parse(player, event.getInventory().getMatrix());
        if (selected.isEmpty()) {
            event.setCancelled(true);
            event.getInventory().setResult(null);
            return;
        }
        ParsedCraft parsed = selected.orElseThrow();

        boolean shift = event.isShiftClick();
        boolean ordinaryClick = event.getClick() == ClickType.LEFT
                || event.getClick() == ClickType.RIGHT;
        ItemStack cursor = event.getCursor();
        if ((!shift && (!ordinaryClick || (cursor != null && !cursor.getType().isAir())))
                || (shift && emptyStorageSlots(player) < 2)) {
            event.setCancelled(true);
            player.sendActionBar(Component.text(
                    "Make room for the item and enchanted book.", NamedTextColor.RED));
            return;
        }

        CompletedCraft completed = complete(parsed, event.getInventory().getMatrix());
        event.setCancelled(true);
        event.getInventory().setMatrix(completed.remainingMatrix());
        event.getInventory().setResult(null);

        if (shift) {
            deliver(player, completed.enchantedBook());
            deliver(player, completed.strippedItem());
        } else {
            player.setItemOnCursor(completed.enchantedBook());
            deliver(player, completed.strippedItem());
        }
        player.sendActionBar(Component.text(
                "Extracted " + parsed.result().enchantmentCount()
                        + (parsed.result().enchantmentCount() == 1
                        ? " enchantment." : " enchantments."),
                NamedTextColor.LIGHT_PURPLE));
    }

    Optional<ParsedCraft> parse(Player player, ItemStack[] matrix) {
        if (!environment.activeClassGuard().isActive(player, OfficialClassIds.TINKERER)) {
            return Optional.empty();
        }
        int bookSlot = -1;
        int itemSlot = -1;
        for (int slot = 0; slot < matrix.length; slot++) {
            ItemStack item = matrix[slot];
            if (item == null || item.getType().isAir()) {
                continue;
            }
            if (environment.itemTagger().is(item, bookId)) {
                if (bookSlot >= 0) {
                    return Optional.empty();
                }
                bookSlot = slot;
            } else {
                if (itemSlot >= 0) {
                    return Optional.empty();
                }
                itemSlot = slot;
            }
        }
        if (bookSlot < 0 || itemSlot < 0) {
            return Optional.empty();
        }
        int selectedBookSlot = bookSlot;
        int selectedItemSlot = itemSlot;
        return extraction.extract(matrix[selectedItemSlot])
                .map(result -> new ParsedCraft(
                        selectedBookSlot, selectedItemSlot, result));
    }

    static CompletedCraft complete(ParsedCraft parsed, ItemStack[] currentMatrix) {
        ParsedCraft checked = Objects.requireNonNull(parsed, "parsed");
        ItemStack[] remaining = Arrays.stream(Objects.requireNonNull(
                        currentMatrix, "currentMatrix"))
                .map(item -> item == null ? null : item.clone())
                .toArray(ItemStack[]::new);
        if (checked.bookSlot() < 0 || checked.bookSlot() >= remaining.length
                || checked.itemSlot() < 0 || checked.itemSlot() >= remaining.length
                || remaining[checked.bookSlot()] == null
                || remaining[checked.bookSlot()].getAmount() <= 0
                || remaining[checked.itemSlot()] == null) {
            throw new IllegalArgumentException("Crafting matrix changed before extraction");
        }
        ItemStack books = remaining[checked.bookSlot()];
        if (books.getAmount() == 1) {
            remaining[checked.bookSlot()] = null;
        } else {
            books.setAmount(books.getAmount() - 1);
        }
        remaining[checked.itemSlot()] = null;
        return new CompletedCraft(
                remaining,
                checked.result().strippedItem(),
                checked.result().enchantedBook());
    }

    private void registerRecipe() {
        List<Material> eligibleMaterials = Arrays.stream(Material.values())
                .filter(material -> !material.name().startsWith("LEGACY_"))
                .filter(material -> material.getMaxDurability() > 0)
                .filter(material -> !TinkererEnchantExtraction.isArmor(material))
                .toList();
        ShapelessRecipe recipe = new ShapelessRecipe(
                recipeKey, new ItemStack(Material.ENCHANTED_BOOK));
        recipe.addIngredient(Material.BOOK);
        recipe.addIngredient(new RecipeChoice.MaterialChoice(eligibleMaterials));
        Bukkit.addRecipe(recipe);
    }

    private boolean containsTinkererBook(ItemStack[] matrix) {
        return Arrays.stream(matrix).anyMatch(item ->
                environment.itemTagger().is(item, bookId));
    }

    private boolean isExtractionRecipe(Recipe recipe) {
        return recipe instanceof Keyed keyed && recipeKey.equals(keyed.getKey());
    }

    private static int emptyStorageSlots(Player player) {
        int count = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item == null || item.getType().isAir()) {
                count++;
            }
        }
        return count;
    }

    private static void deliver(Player player, ItemStack item) {
        player.getInventory().addItem(item).values().forEach(leftover ->
                player.getWorld().dropItemNaturally(player.getLocation(), leftover));
    }

    record ParsedCraft(
            int bookSlot,
            int itemSlot,
            TinkererEnchantExtraction.Result result
    ) {
    }

    record CompletedCraft(
            ItemStack[] remainingMatrix,
            ItemStack strippedItem,
            ItemStack enchantedBook
    ) {
        CompletedCraft {
            remainingMatrix = Arrays.stream(Objects.requireNonNull(
                            remainingMatrix, "remainingMatrix"))
                    .map(item -> item == null ? null : item.clone())
                    .toArray(ItemStack[]::new);
            strippedItem = Objects.requireNonNull(strippedItem, "strippedItem").clone();
            enchantedBook = Objects.requireNonNull(enchantedBook, "enchantedBook").clone();
        }

        @Override
        public ItemStack[] remainingMatrix() {
            return Arrays.stream(remainingMatrix)
                    .map(item -> item == null ? null : item.clone())
                    .toArray(ItemStack[]::new);
        }

        @Override
        public ItemStack strippedItem() {
            return strippedItem.clone();
        }

        @Override
        public ItemStack enchantedBook() {
            return enchantedBook.clone();
        }
    }
}
