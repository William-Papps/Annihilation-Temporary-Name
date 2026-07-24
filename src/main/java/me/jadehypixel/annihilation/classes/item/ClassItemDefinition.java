package me.jadehypixel.annihilation.classes.item;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Bukkit-independent description of a starter/class item.
 */
public record ClassItemDefinition(
        ClassItemId id,
        String materialKey,
        int amount,
        String displayName,
        List<String> lore,
        Map<String, Integer> enchantments,
        boolean unbreakable,
        Optional<PotionItemData> potion,
        ClassItemPolicy policy
) {
    private static final Pattern NAMESPACED_KEY =
            Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public ClassItemDefinition {
        id = Objects.requireNonNull(id, "id");
        materialKey = normalizedKey(materialKey, "materialKey");
        if (amount <= 0 || amount > 64) {
            throw new IllegalArgumentException("amount must be between 1 and 64");
        }
        displayName = requireText(displayName, "displayName");
        lore = List.copyOf(Objects.requireNonNull(lore, "lore"));
        if (lore.stream().anyMatch(line -> line == null || line.isBlank())) {
            throw new IllegalArgumentException("lore cannot contain blank lines");
        }
        Map<String, Integer> normalizedEnchantments = new LinkedHashMap<>();
        Objects.requireNonNull(enchantments, "enchantments").forEach((key, level) -> {
            String normalizedKey = normalizedKey(key, "enchantment key");
            if (level == null || level <= 0) {
                throw new IllegalArgumentException("enchantment level must be positive");
            }
            if (normalizedEnchantments.putIfAbsent(normalizedKey, level) != null) {
                throw new IllegalArgumentException("Duplicate enchantment: " + normalizedKey);
            }
        });
        enchantments = Map.copyOf(normalizedEnchantments);
        potion = Objects.requireNonNull(potion, "potion");
        policy = Objects.requireNonNull(policy, "policy");
    }

    public static ClassItemDefinition simple(
            ClassItemId id,
            String materialKey,
            int amount,
            String displayName,
            ClassItemPolicy policy
    ) {
        return new ClassItemDefinition(
                id, materialKey, amount, displayName, List.of(), Map.of(), false, Optional.empty(), policy);
    }

    private static String normalizedKey(String value, String field) {
        String checked = requireText(value, field).toLowerCase(Locale.ROOT);
        if (!NAMESPACED_KEY.matcher(checked).matches()) {
            throw new IllegalArgumentException("Invalid namespaced " + field + ": " + value);
        }
        return checked;
    }

    private static String requireText(String value, String field) {
        String checked = Objects.requireNonNull(value, field).trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException(field + " cannot be blank");
        }
        return checked;
    }
}
