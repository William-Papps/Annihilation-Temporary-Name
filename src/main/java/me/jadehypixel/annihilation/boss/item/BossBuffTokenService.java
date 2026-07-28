package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.boss.BossType;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Creates unique one-use tokens and owns their server-thread redemption ledger. */
public final class BossBuffTokenService {
    private final NamespacedKey itemIdKey;
    private final NamespacedKey categoryKey;
    private final NamespacedKey markerKey;
    private final NamespacedKey tokenIdKey;
    private final NamespacedKey matchKey;
    private final NamespacedKey encounterKey;
    private final NamespacedKey bossTypeKey;
    private final NamespacedKey teamKey;
    private final NamespacedKey createdKey;
    private final Set<UUID> redeemed = new HashSet<>();

    public BossBuffTokenService(Plugin plugin) {
        itemIdKey = new NamespacedKey(plugin, "special_item_id");
        categoryKey = new NamespacedKey(plugin, "special_item_category");
        markerKey = new NamespacedKey(plugin, "boss_buff_token");
        tokenIdKey = new NamespacedKey(plugin, "boss_buff_token_id");
        matchKey = new NamespacedKey(plugin, "source_match_id");
        encounterKey = new NamespacedKey(plugin, "source_encounter_id");
        bossTypeKey = new NamespacedKey(plugin, "source_boss");
        teamKey = new NamespacedKey(plugin, "boss_buff_recipient_team");
        createdKey = new NamespacedKey(plugin, "boss_buff_creation_timestamp");
    }

    public ItemStack create(
            String matchId,
            UUID encounterId,
            BossType boss,
            TeamId team
    ) {
        ItemStack item = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Boss Buff", NamedTextColor.LIGHT_PURPLE)
                .decorate(TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                lore("Right-click to open the Boss Shop"),
                lore("Choose one reward"),
                lore("Consumed after a successful selection")));
        PersistentDataContainer data = meta.getPersistentDataContainer();
        data.set(itemIdKey, PersistentDataType.STRING, "boss_buff");
        data.set(categoryKey, PersistentDataType.STRING,
                SpecialItemCategory.BOSS_BUFF_TOKEN.name());
        data.set(markerKey, PersistentDataType.BYTE, (byte) 1);
        data.set(tokenIdKey, PersistentDataType.STRING, UUID.randomUUID().toString());
        data.set(matchKey, PersistentDataType.STRING, matchId);
        data.set(encounterKey, PersistentDataType.STRING, encounterId.toString());
        data.set(bossTypeKey, PersistentDataType.STRING, boss.name());
        data.set(teamKey, PersistentDataType.STRING, team.name());
        data.set(createdKey, PersistentDataType.LONG, Instant.now().toEpochMilli());
        item.setItemMeta(meta);
        return item;
    }

    public Optional<Token> read(ItemStack item) {
        if (item == null || item.getType() != Material.NETHER_STAR || !item.hasItemMeta()) {
            return Optional.empty();
        }
        PersistentDataContainer data = item.getItemMeta().getPersistentDataContainer();
        if (!data.has(markerKey, PersistentDataType.BYTE)) {
            return Optional.empty();
        }
        try {
            UUID tokenId = UUID.fromString(required(data, tokenIdKey));
            UUID encounterId = UUID.fromString(required(data, encounterKey));
            BossType boss = BossType.valueOf(required(data, bossTypeKey));
            TeamId team = TeamId.valueOf(required(data, teamKey));
            Long created = data.get(createdKey, PersistentDataType.LONG);
            return Optional.of(new Token(tokenId, required(data, matchKey),
                    encounterId, boss, team, created == null ? 0L : created));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    public boolean redeemed(UUID tokenId) {
        return redeemed.contains(tokenId);
    }

    /**
     * Atomically removes one matching token and inserts a fresh complete reward.
     * The original inventory is restored if Bukkit unexpectedly returns leftovers.
     */
    public RedemptionResult redeem(
            PlayerInventory inventory,
            UUID tokenId,
            ItemStack reward
    ) {
        Objects.requireNonNull(inventory, "inventory");
        Objects.requireNonNull(tokenId, "tokenId");
        ItemStack checkedReward = Objects.requireNonNull(reward, "reward").clone();
        if (redeemed.contains(tokenId)) {
            return RedemptionResult.REDEEMED;
        }
        ItemStack[] before = cloneContents(inventory.getStorageContents());
        int tokenSlot = findToken(before, tokenId);
        ItemStack offhandBefore = inventory.getItemInOffHand().clone();
        boolean offhandToken = tokenSlot < 0 && read(offhandBefore)
                .map(Token::id).filter(tokenId::equals).isPresent();
        if (tokenSlot < 0 && !offhandToken) {
            return RedemptionResult.TOKEN_MISSING;
        }
        ItemStack[] simulated = cloneContents(before);
        if (tokenSlot >= 0) {
            consumeOne(simulated, tokenSlot);
        }
        if (!fits(simulated, checkedReward)) {
            return RedemptionResult.INVENTORY_FULL;
        }
        inventory.setStorageContents(simulated);
        if (offhandToken) {
            inventory.setItemInOffHand(ItemStack.empty());
        }
        if (!inventory.addItem(checkedReward).isEmpty()) {
            inventory.setStorageContents(before);
            inventory.setItemInOffHand(offhandBefore);
            return RedemptionResult.INVENTORY_FULL;
        }
        redeemed.add(tokenId);
        return RedemptionResult.SUCCESS;
    }

    public void clearMatch() {
        redeemed.clear();
    }

    private int findToken(ItemStack[] contents, UUID tokenId) {
        for (int slot = 0; slot < contents.length; slot++) {
            if (read(contents[slot]).map(Token::id).filter(tokenId::equals).isPresent()) {
                return slot;
            }
        }
        return -1;
    }

    static boolean fits(ItemStack[] contents, ItemStack incoming) {
        int remaining = incoming.getAmount();
        for (ItemStack slot : contents) {
            if (slot == null || slot.getType().isAir()) {
                remaining -= incoming.getMaxStackSize();
            } else if (slot.isSimilar(incoming)) {
                remaining -= Math.max(0, slot.getMaxStackSize() - slot.getAmount());
            }
            if (remaining <= 0) {
                return true;
            }
        }
        return false;
    }

    private static void consumeOne(ItemStack[] contents, int slot) {
        ItemStack token = contents[slot];
        if (token.getAmount() <= 1) {
            contents[slot] = null;
        } else {
            token.setAmount(token.getAmount() - 1);
        }
    }

    private static ItemStack[] cloneContents(ItemStack[] contents) {
        ItemStack[] result = new ItemStack[contents.length];
        for (int index = 0; index < contents.length; index++) {
            result[index] = contents[index] == null ? null : contents[index].clone();
        }
        return result;
    }

    private static String required(PersistentDataContainer data, NamespacedKey key) {
        String value = data.get(key, PersistentDataType.STRING);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing token metadata");
        }
        return value;
    }

    private static Component lore(String value) {
        return Component.text(value, NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false);
    }

    public record Token(
            UUID id,
            String matchId,
            UUID encounterId,
            BossType boss,
            TeamId team,
            long createdAt
    ) {
    }

    public enum RedemptionResult {
        SUCCESS,
        TOKEN_MISSING,
        INVENTORY_FULL,
        REDEEMED
    }
}
