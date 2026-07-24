package me.jadehypixel.annihilation.classes.impl.tinkerer;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemTagger;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.plugin.PluginMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TinkererEnchantExtractionTest {
    private PluginMock plugin;
    private ClassItemTagger tagger;
    private TinkererEnchantExtraction extraction;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        tagger = new ClassItemTagger(plugin);
        extraction = new TinkererEnchantExtraction(plugin, tagger);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void movesAllVanillaAndCustomEnchantmentsIntoOneOrdinaryBook() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        sword.addUnsafeEnchantment(Enchantment.SHARPNESS, 4);
        sword.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
        ItemMeta meta = sword.getItemMeta();
        NamespacedKey thor = new NamespacedKey(plugin, "thor_level");
        meta.getPersistentDataContainer().set(thor, PersistentDataType.INTEGER, 2);
        meta.lore(java.util.List.of(Component.text("Thor II")));
        sword.setItemMeta(meta);

        TinkererEnchantExtraction.Result result = extraction.extract(sword).orElseThrow();

        assertEquals(3, result.enchantmentCount());
        assertTrue(result.strippedItem().getEnchantments().isEmpty());
        assertFalse(result.strippedItem().getItemMeta().getPersistentDataContainer().has(thor));
        EnchantmentStorageMeta bookMeta = (EnchantmentStorageMeta)
                result.enchantedBook().getItemMeta();
        assertEquals(4, bookMeta.getStoredEnchantLevel(Enchantment.SHARPNESS));
        assertEquals(3, bookMeta.getStoredEnchantLevel(Enchantment.UNBREAKING));
        assertEquals(2, bookMeta.getPersistentDataContainer().getOrDefault(
                thor, PersistentDataType.INTEGER, 0));
        assertTrue(tagger.identify(result.enchantedBook()).isEmpty());
    }

    @Test
    void rejectsDamagedArmorAndFrameworkClassItems() {
        ItemStack damaged = enchanted(Material.IRON_PICKAXE, Enchantment.EFFICIENCY);
        Damageable damagedMeta = (Damageable) damaged.getItemMeta();
        damagedMeta.setDamage(1);
        damaged.setItemMeta(damagedMeta);

        ItemStack armor = enchanted(Material.DIAMOND_CHESTPLATE, Enchantment.PROTECTION);
        ItemStack classItem = enchanted(Material.DIAMOND_SWORD, Enchantment.SHARPNESS);
        tagger.tag(classItem, ClassItemId.of(OfficialClassIds.TINKERER, "test"));

        assertTrue(extraction.extract(damaged).isEmpty());
        assertTrue(extraction.extract(armor).isEmpty());
        assertTrue(extraction.extract(classItem).isEmpty());
    }

    private static ItemStack enchanted(Material material, Enchantment enchantment) {
        ItemStack item = new ItemStack(material);
        item.addUnsafeEnchantment(enchantment, 1);
        return item;
    }
}
