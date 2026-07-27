package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Secure fixed-layout Boss Shop with token-backed one-choice transactions. */
public final class BossShopService implements Listener {
    public static final int SIZE = 54;
    private final SpecialItemRegistry registry;
    private final SpecialItemFactory factory;
    private final BossBuffTokenService tokens;
    private final Supplier<String> currentMatch;
    private final Predicate<Player> eligible;
    private final Function<UUID, Optional<TeamId>> teams;
    private final Map<Integer, SpecialItemId> itemsBySlot = new HashMap<>();
    private final Map<UUID, Integer> lastOpenTick = new HashMap<>();

    public BossShopService(
            SpecialItemRegistry registry,
            SpecialItemFactory factory,
            BossBuffTokenService tokens,
            Supplier<String> currentMatch,
            Predicate<Player> eligible,
            Function<UUID, Optional<TeamId>> teams
    ) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.factory = Objects.requireNonNull(factory, "factory");
        this.tokens = Objects.requireNonNull(tokens, "tokens");
        this.currentMatch = Objects.requireNonNull(currentMatch, "currentMatch");
        this.eligible = Objects.requireNonNull(eligible, "eligible");
        this.teams = Objects.requireNonNull(teams, "teams");
        registry.shopItems().forEach(definition ->
                itemsBySlot.put(definition.shopSlot().orElseThrow(), definition.id()));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onUse(PlayerInteractEvent event) {
        if (!event.getAction().isRightClick()
                || event.getHand() == null
                || tokens.read(event.getItem()).isEmpty()) {
            return;
        }
        event.setCancelled(true);
        int currentTick = Bukkit.getCurrentTick();
        if (lastOpenTick.getOrDefault(
                event.getPlayer().getUniqueId(), -1) == currentTick) {
            return;
        }
        BossBuffTokenService.Token token = tokens.read(event.getItem()).orElseThrow();
        if (!valid(event.getPlayer(), token) || tokens.redeemed(token.id())) {
            event.getPlayer().sendActionBar(Component.text(
                    "This Boss Buff is stale or already redeemed.", NamedTextColor.RED));
            return;
        }
        lastOpenTick.put(event.getPlayer().getUniqueId(), currentTick);
        open(event.getPlayer(), token);
    }

    public void open(Player player, BossBuffTokenService.Token token) {
        BossShopGuiHolder holder = new BossShopGuiHolder(
                player.getUniqueId(), token.id(), token.matchId());
        Inventory inventory = Bukkit.createInventory(holder, SIZE,
                Component.text("Boss Shop", NamedTextColor.LIGHT_PURPLE));
        ItemStack filler = filler();
        for (int slot = 0; slot < SIZE; slot++) {
            inventory.setItem(slot, filler.clone());
        }
        itemsBySlot.forEach((slot, id) ->
                inventory.setItem(slot, factory.catalogueIcon(id)));
        player.openInventory(inventory);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof BossShopGuiHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || !holder.playerId().equals(player.getUniqueId())
                || event.getRawSlot() < 0
                || event.getRawSlot() >= event.getView().getTopInventory().getSize()) {
            return;
        }
        SpecialItemId selected = itemsBySlot.get(event.getRawSlot());
        if (selected == null
                || !Objects.equals(holder.matchId(), currentMatch.get())) {
            return;
        }
        Optional<BossBuffTokenService.Token> token = findToken(player, holder.tokenId());
        if (token.isEmpty() || !valid(player, token.orElseThrow())) {
            player.closeInventory();
            player.sendActionBar(Component.text(
                    "That Boss Buff is no longer valid.", NamedTextColor.RED));
            return;
        }
        BossBuffTokenService.RedemptionResult result = tokens.redeem(
                player.getInventory(), holder.tokenId(), factory.create(selected));
        switch (result) {
            case SUCCESS -> {
                player.closeInventory();
                player.sendMessage(Component.text(
                        "Boss Buff redeemed: " + registry.require(selected).displayName(),
                        NamedTextColor.LIGHT_PURPLE));
            }
            case INVENTORY_FULL -> player.sendActionBar(Component.text(
                    "Free enough inventory space for the complete reward.",
                    NamedTextColor.RED));
            case TOKEN_MISSING, REDEEMED -> {
                player.closeInventory();
                player.sendActionBar(Component.text(
                        "That Boss Buff is no longer valid.", NamedTextColor.RED));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof BossShopGuiHolder) {
            event.setCancelled(true);
        }
    }

    private boolean valid(Player player, BossBuffTokenService.Token token) {
        return eligible.test(player)
                && Objects.equals(token.matchId(), currentMatch.get())
                && teams.apply(player.getUniqueId()).filter(token.team()::equals).isPresent();
    }

    private Optional<BossBuffTokenService.Token> findToken(Player player, UUID tokenId) {
        for (ItemStack item : player.getInventory().getStorageContents()) {
            Optional<BossBuffTokenService.Token> token = tokens.read(item);
            if (token.map(BossBuffTokenService.Token::id)
                    .filter(tokenId::equals).isPresent()) {
                return token;
            }
        }
        return tokens.read(player.getInventory().getItemInOffHand())
                .filter(token -> token.id().equals(tokenId));
    }

    static ItemStack filler() {
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        var meta = filler.getItemMeta();
        meta.displayName(Component.text(" ")
                .decoration(TextDecoration.ITALIC, false));
        filler.setItemMeta(meta);
        return filler;
    }
}
