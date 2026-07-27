package me.jadehypixel.annihilation.boss.loot;

import me.jadehypixel.annihilation.boss.BossType;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BossBuffLootRepositoryTest {
    @TempDir
    Path directory;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void editorReplacementPersistsExactItemMetadata() {
        ItemStack reward = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = reward.getItemMeta();
        meta.displayName(Component.text("Firwen Team Reward"));
        meta.setUnbreakable(true);
        reward.setItemMeta(meta);

        BossBuffLootRepository repository = new BossBuffLootRepository(
                directory, Logger.getAnonymousLogger());
        repository.replace(BossType.FIRWEN, List.of(reward));

        BossBuffLootRepository reloaded = new BossBuffLootRepository(
                directory, Logger.getAnonymousLogger());
        assertEquals(1, reloaded.entries(BossType.FIRWEN).size());
        assertTrue(reloaded.entries(BossType.FIRWEN).getFirst().template()
                .orElseThrow().isSimilar(reward));
        assertTrue(reloaded.selectTemplate(BossType.FIRWEN,
                new java.util.Random(1L)).orElseThrow().isSimilar(reward));
    }
}
