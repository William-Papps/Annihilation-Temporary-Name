package me.jadehypixel.annihilation.classes.menu;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.ClassMetadata;
import me.jadehypixel.annihilation.classes.ClassSource;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.unlock.DefaultUnlock;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.plugin.PluginMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassMenuItemFactoryTest {
    @Test
    void selectionEntriesRenderTheExistingDescriptionInAqua() {
        MockBukkit.mock();
        try {
            PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
            ClassMenuItemFactory factory = new ClassMenuItemFactory(new NamespacedKey(plugin, "class_menu_id"));

            ItemStack item = factory.selectionEntry(metadata(), NamedTextColor.LIGHT_PURPLE);

            assertEquals(Material.FISHING_ROD, item.getType());
            assertEquals(4, item.getItemMeta().lore().size());
            assertEquals(NamedTextColor.AQUA, item.getItemMeta().lore().getFirst().color());
            assertEquals(NamedTextColor.AQUA, item.getItemMeta().lore().get(2).color());
        } finally {
            MockBukkit.unmock();
        }
    }

    @Test
    void lockedShopEntriesUseBarriersButRetainTheClassIdentity() {
        MockBukkit.mock();
        try {
            PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
            NamespacedKey key = new NamespacedKey(plugin, "class_menu_id");
            ClassMenuItemFactory factory = new ClassMenuItemFactory(key);

            ItemStack item = factory.shopEntry(metadata(), false, false, 25000);

            assertEquals(Material.BARRIER, item.getType());
            assertEquals(OfficialClassIds.SCOUT.value(), item.getItemMeta().getPersistentDataContainer()
                    .get(key, PersistentDataType.STRING));
            assertTrue(item.getItemMeta().lore().stream().anyMatch(line -> line.toString().contains("Locked")));
            assertTrue(item.getItemMeta().lore().stream().anyMatch(line -> line.toString().contains("25000 XP")));
        } finally {
            MockBukkit.unmock();
        }
    }

    private ClassMetadata metadata() {
        return new ClassMetadata(
                OfficialClassIds.SCOUT,
                "Scout",
                "minecraft:fishing_rod",
                "You are the feet.",
                List.of("Use your grapple to ascend to new heights.", "Gain perspective on the battlefield!"),
                new DefaultUnlock(),
                List.of(ClassSource.of("Official wiki", "https://wiki.shotbow.net/Scout")));
    }
}
