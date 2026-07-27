package me.jadehypixel.annihilation.boss.item;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.MusicInstrument;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.MusicInstrumentMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Creates fresh official reward stacks; callers never receive catalogue icons. */
public final class SpecialItemFactory {
    private static final java.util.Map<Enchantment, String> ENCHANTMENT_NAMES =
            java.util.Map.ofEntries(
                    java.util.Map.entry(Enchantment.PROTECTION, "Protection"),
                    java.util.Map.entry(Enchantment.UNBREAKING, "Unbreaking"),
                    java.util.Map.entry(Enchantment.MENDING, "Mending"),
                    java.util.Map.entry(Enchantment.EFFICIENCY, "Efficiency"),
                    java.util.Map.entry(Enchantment.FORTUNE, "Fortune"),
                    java.util.Map.entry(Enchantment.POWER, "Power"),
                    java.util.Map.entry(Enchantment.FLAME, "Flame"),
                    java.util.Map.entry(Enchantment.INFINITY, "Infinity"),
                    java.util.Map.entry(Enchantment.FIRE_ASPECT, "Fire Aspect"),
                    java.util.Map.entry(Enchantment.LOOTING, "Looting"),
                    java.util.Map.entry(Enchantment.SHARPNESS, "Sharpness"),
                    java.util.Map.entry(Enchantment.DEPTH_STRIDER, "Depth Strider"));
    private final Plugin plugin;
    private final SpecialItemRegistry registry;
    private final SpecialItemTagger tagger;

    public SpecialItemFactory(
            Plugin plugin,
            SpecialItemRegistry registry,
            SpecialItemTagger tagger
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.registry = Objects.requireNonNull(registry, "registry");
        this.tagger = Objects.requireNonNull(tagger, "tagger");
    }

    public ItemStack create(SpecialItemId id) {
        SpecialItemDefinition definition = registry.require(id);
        ItemStack item = switch (id) {
            case HELMET_OF_EXTINGUISHMENT -> armor(Material.CHAINMAIL_HELMET,
                    Enchantment.PROTECTION, 5, Enchantment.UNBREAKING, 3,
                    Enchantment.MENDING, 5);
            case CHESTPLATE_OF_FORTITUDE -> armor(Material.CHAINMAIL_CHESTPLATE,
                    Enchantment.PROTECTION, 5, Enchantment.UNBREAKING, 3,
                    Enchantment.MENDING, 5);
            case LEGGINGS_OF_SWIFTNESS -> armor(Material.CHAINMAIL_LEGGINGS,
                    Enchantment.PROTECTION, 5, Enchantment.UNBREAKING, 3,
                    Enchantment.MENDING, 5);
            case BOOTS_OF_GRACE -> armor(Material.CHAINMAIL_BOOTS,
                    Enchantment.PROTECTION, 5, Enchantment.UNBREAKING, 3,
                    Enchantment.MENDING, 5);
            case PICK_OF_SPEED -> enchanted(Material.GOLDEN_PICKAXE,
                    Enchantment.EFFICIENCY, 3, Enchantment.UNBREAKING, 10);
            case PICK_OF_FORTUNE -> enchanted(Material.GOLDEN_PICKAXE,
                    Enchantment.FORTUNE, 3, Enchantment.UNBREAKING, 10);
            case BOW_OF_POWER -> enchanted(Material.BOW,
                    Enchantment.POWER, 3, Enchantment.FLAME, 1);
            case BOW_OF_AETHER -> enchanted(Material.BOW,
                    Enchantment.INFINITY, 1);
            case SWORD_OF_VENOM -> new ItemStack(Material.DIAMOND_SWORD);
            case SWORD_OF_FLAMES -> enchanted(Material.DIAMOND_SWORD,
                    Enchantment.FIRE_ASPECT, 3, Enchantment.UNBREAKING, 10);
            case SWORD_OF_LOOTING -> enchanted(Material.GOLDEN_SWORD,
                    Enchantment.LOOTING, 1);
            case SPLASH_POTION_OF_STRENGTH -> potion(true,
                    PotionEffectType.STRENGTH, 3600, 0);
            case SPLASH_POTION_OF_INVISIBILITY -> potion(true,
                    PotionEffectType.INVISIBILITY, 9600, 0);
            case SPLASH_POTION_OF_REGENERATION -> potion(true,
                    PotionEffectType.REGENERATION, 900, 0);
            case POTION_OF_HASTE -> potion(false, PotionEffectType.HASTE, 600, 1);
            case SPLASH_POTION_OF_POISON -> potion(true,
                    PotionEffectType.POISON, 900, 0);
            case ANCESTRAL_KEYSTONE -> new ItemStack(Material.NETHERITE_SCRAP);
            case BULLS_HOOVES -> armor(Material.NETHERITE_BOOTS,
                    Enchantment.PROTECTION, 3, Enchantment.UNBREAKING, 2);
            case CROWN_OF_THE_WITHERED -> crown();
            case DETONATORS_MARK -> enchanted(Material.BOW, Enchantment.POWER, 2);
            case DOOMCARVER -> enchanted(Material.DIAMOND_SWORD,
                    Enchantment.SHARPNESS, 3, Enchantment.UNBREAKING, 2);
            case EARTH_SHAKER -> enchanted(Material.DIAMOND_AXE,
                    Enchantment.SHARPNESS, 3, Enchantment.UNBREAKING, 2);
            case FIRWENS_FURY -> enchanted(Material.BOW,
                    Enchantment.POWER, 2, Enchantment.FLAME, 1);
            case FORGE_WALKERS_LEGGINGS -> armor(Material.NETHERITE_LEGGINGS,
                    Enchantment.PROTECTION, 3, Enchantment.UNBREAKING, 2);
            case GLUTTONS_EDGE -> enchanted(Material.DIAMOND_SWORD,
                    Enchantment.SHARPNESS, 3, Enchantment.UNBREAKING, 2);
            case HORN_OF_THE_NORTH -> horn();
            case MOLTENBREAKER -> enchanted(Material.NETHERITE_PICKAXE,
                    Enchantment.EFFICIENCY, 3);
            case PERMAFROST_CORE -> armor(Material.NETHERITE_CHESTPLATE,
                    Enchantment.PROTECTION, 3, Enchantment.UNBREAKING, 2);
            case PHANTOM_BLADE -> enchanted(Material.DIAMOND_SWORD,
                    Enchantment.SHARPNESS, 3, Enchantment.UNBREAKING, 2);
            case REAPERS_SCYTHE -> enchanted(Material.GOLDEN_HOE,
                    Enchantment.SHARPNESS, 10, Enchantment.UNBREAKING, 10);
            case SAVAGE_RATION -> savageRation();
            case SNOWPIERCER -> enchanted(Material.BOW, Enchantment.POWER, 4);
            case STOMPER -> enchanted(Material.BOW, Enchantment.POWER, 2);
            case TUNDRA_STRIDERS -> armor(Material.NETHERITE_BOOTS,
                    Enchantment.PROTECTION, 3, Enchantment.DEPTH_STRIDER, 3,
                    Enchantment.UNBREAKING, 2);
            case WINTERS_WRATH -> armor(Material.NETHERITE_CHESTPLATE,
                    Enchantment.PROTECTION, 3, Enchantment.UNBREAKING, 2);
            case WITHER_SHOT -> enchanted(Material.BOW,
                    Enchantment.POWER, 3, Enchantment.UNBREAKING, 2);
            case WITHERED_RETRIBUTION -> armor(Material.NETHERITE_LEGGINGS,
                    Enchantment.PROTECTION, 3, Enchantment.UNBREAKING, 2);
        };
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(definition.displayName(), color(definition.category()))
                .decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        definition.abilityLore().forEach(line -> lore.add(lore(line)));
        if (definition.category() == SpecialItemCategory.LEGENDARY) {
            lore.add(lore("Source: " + definition.source().displayName()
                    + (definition.source().active() ? " (active)" : " (inactive)")));
            if (!definition.cooldownLore().equals("None")) {
                lore.add(lore("Cooldown: " + definition.cooldownLore()));
            }
            if (!definition.durabilityLore().equals("None")
                    && !definition.durabilityLore().equals("Normal")) {
                lore.add(lore("Ability durability: " + definition.durabilityLore()));
            }
        }
        if (!lore.isEmpty()) {
            meta.lore(lore);
        }
        item.setItemMeta(meta);
        return tagger.tag(item, id, definition.category());
    }

    public ItemStack catalogueIcon(SpecialItemId id) {
        ItemStack icon = create(id);
        ItemMeta meta = icon.getItemMeta();
        List<Component> lore = new ArrayList<>(
                meta.lore() == null ? List.of() : meta.lore());
        if (!icon.getEnchantments().isEmpty()) {
            String enchantments = icon.getEnchantments().entrySet().stream()
                    .map(entry -> readableEnchantment(entry.getKey())
                            + " " + entry.getValue())
                    .collect(java.util.stream.Collectors.joining(", "));
            lore.add(lore("Enchantments: " + enchantments));
        } else {
            lore.add(lore("Enchantments: None"));
        }
        lore.add(lore("ID: " + id.id()));
        meta.lore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    private ItemStack crown() {
        ItemStack item = armor(Material.WITHER_SKELETON_SKULL,
                Enchantment.PROTECTION, 3);
        ItemMeta meta = item.getItemMeta();
        meta.addAttributeModifier(Attribute.ARMOR, new AttributeModifier(
                new NamespacedKey(plugin, "wither_crown_armor"), 3.0D,
                AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.HEAD));
        meta.addAttributeModifier(Attribute.ARMOR_TOUGHNESS, new AttributeModifier(
                new NamespacedKey(plugin, "wither_crown_toughness"), 3.0D,
                AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.HEAD));
        meta.addAttributeModifier(Attribute.KNOCKBACK_RESISTANCE, new AttributeModifier(
                new NamespacedKey(plugin, "wither_crown_knockback"), 0.1D,
                AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.HEAD));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack horn() {
        ItemStack item = new ItemStack(Material.GOAT_HORN);
        if (item.getItemMeta() instanceof MusicInstrumentMeta meta) {
            meta.setInstrument(MusicInstrument.PONDER_GOAT_HORN);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack savageRation() {
        ItemStack item = new ItemStack(Material.DRIED_KELP);
        item.setData(io.papermc.paper.datacomponent.DataComponentTypes.FOOD,
                io.papermc.paper.datacomponent.item.FoodProperties.food()
                        .nutrition(4).saturation(12.8F).canAlwaysEat(false));
        item.setData(io.papermc.paper.datacomponent.DataComponentTypes.CONSUMABLE,
                io.papermc.paper.datacomponent.item.Consumable.consumable()
                        .consumeSeconds(0.4F)
                        .animation(io.papermc.paper.datacomponent.item.consumable
                                .ItemUseAnimation.EAT)
                        .sound(net.kyori.adventure.key.Key.key(
                                "minecraft:entity.generic.eat"))
                        .hasConsumeParticles(true));
        return item;
    }

    private static ItemStack potion(
            boolean splash,
            PotionEffectType effect,
            int ticks,
            int amplifier
    ) {
        ItemStack item = new ItemStack(splash ? Material.SPLASH_POTION : Material.POTION);
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        meta.setBasePotionType(PotionType.AWKWARD);
        meta.addCustomEffect(new PotionEffect(
                effect, ticks, amplifier, false, true, true), true);
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack armor(Material material, Object... enchantments) {
        return enchanted(material, enchantments);
    }

    private static ItemStack enchanted(Material material, Object... enchantments) {
        ItemStack item = new ItemStack(material);
        for (int index = 0; index < enchantments.length; index += 2) {
            item.addUnsafeEnchantment(
                    (Enchantment) enchantments[index],
                    (Integer) enchantments[index + 1]);
        }
        return item;
    }

    private static NamedTextColor color(SpecialItemCategory category) {
        return category == SpecialItemCategory.LEGENDARY
                ? NamedTextColor.GOLD : NamedTextColor.LIGHT_PURPLE;
    }

    private static Component lore(String value) {
        return Component.text(value, NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false);
    }

    private static String readableEnchantment(Enchantment enchantment) {
        return ENCHANTMENT_NAMES.getOrDefault(enchantment, "Enchantment");
    }
}
