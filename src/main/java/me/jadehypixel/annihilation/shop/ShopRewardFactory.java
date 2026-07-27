package me.jadehypixel.annihilation.shop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class ShopRewardFactory {
    private final Map<String, ShopRewardProvider> providers;

    public ShopRewardFactory(Map<String, ShopRewardProvider> replacements) {
        Map<String, ShopRewardProvider> configured = new HashMap<>();
        ShopRewardProvider vanilla = ShopRewardFactory::createMaterialReward;
        configured.put("vanilla", vanilla);
        configured.put("team-door", vanilla);
        configured.put("delaying-block", vanilla);
        configured.putAll(Objects.requireNonNull(replacements, "replacements"));
        providers = Map.copyOf(configured);
    }

    public ShopRewardFactory() {
        this(Map.of());
    }

    public ItemStack create(ShopEntry entry) {
        ShopEntry checked = Objects.requireNonNull(entry, "entry");
        ShopRewardProvider provider = providers.get(checked.rewardProvider());
        if (provider == null) {
            throw new IllegalArgumentException(
                    "No shop reward provider named " + checked.rewardProvider());
        }
        ItemStack reward = Objects.requireNonNull(provider.create(checked), "reward").clone();
        reward.setAmount(checked.rewardAmount());
        return reward;
    }

    private static ItemStack createMaterialReward(ShopEntry entry) {
        ItemStack reward = new ItemStack(entry.rewardMaterial(), entry.rewardAmount());
        if (entry.customRewardName()) {
            ItemMeta meta = reward.getItemMeta();
            meta.displayName(Component.text(entry.singularName(), NamedTextColor.WHITE)
                    .decoration(TextDecoration.ITALIC, false));
            reward.setItemMeta(meta);
        }
        return reward;
    }
}
