package me.jadehypixel.annihilation.portal;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemTagger;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TaggedClassItemRemovalTest {
    private PlayerMock player;
    private ClassItemTagger tagger;
    private ClassId oldClass;

    @BeforeEach
    void setUp() {
        var server = MockBukkit.mock();
        var plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        player = server.addPlayer();
        tagger = new ClassItemTagger(plugin);
        oldClass = ClassId.of("scout");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void removesOnlyPositiveOldClassTagsNotMatchingVanillaMaterial() {
        ItemStack taggedSword = tagger.tag(
                new ItemStack(Material.STONE_SWORD),
                ClassItemId.of(oldClass, "starter_sword"));
        ItemStack earnedSword = new ItemStack(Material.STONE_SWORD);
        ItemStack anotherClass = tagger.tag(
                new ItemStack(Material.STONE_SWORD),
                ClassItemId.of(ClassId.of("civilian"), "starter_sword"));
        player.getInventory().setItem(0, taggedSword);
        player.getInventory().setItem(1, earnedSword);
        player.getInventory().setItem(2, anotherClass);

        TaggedClassItemRemoval.remove(player, item ->
                tagger.identify(item)
                        .filter(id -> id.classId().equals(oldClass)).isPresent());

        assertNull(player.getInventory().getItem(0));
        assertEquals(earnedSword, player.getInventory().getItem(1));
        assertEquals(anotherClass, player.getInventory().getItem(2));
    }
}
