package me.jadehypixel.annihilation.portal;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemPolicy;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarterGearReplacementPolicyTest {
    private static final ClassId TEST_CLASS = ClassId.of("civilian");

    @BeforeAll
    static void startBukkit() {
        MockBukkit.mock();
    }

    @AfterAll
    static void stopBukkit() {
        MockBukkit.unmock();
    }

    @Test
    void suppressesPassiveWoodenToolWhenIronEquivalentExists() {
        assertFalse(StarterGearReplacementPolicy.shouldIssue(
                passive("axe", Material.WOODEN_AXE),
                List.of(new ItemStack(Material.IRON_AXE))));
    }

    @Test
    void suppressesPassiveLeatherArmorWhenIronEquivalentExists() {
        assertFalse(StarterGearReplacementPolicy.shouldIssue(
                passive("chestplate", Material.LEATHER_CHESTPLATE),
                List.of(new ItemStack(Material.IRON_CHESTPLATE))));
    }

    @Test
    void neverSuppressesAUniqueAbilityItem() {
        ClassItemDefinition thorHammer = new ClassItemDefinition(
                ClassItemId.of(TEST_CLASS, "hammer"),
                "minecraft:golden_axe",
                1,
                "Thor Hammer",
                List.of(),
                java.util.Map.of(),
                false,
                java.util.Optional.empty(),
                ClassItemPolicy.standardSoulbound());

        assertTrue(StarterGearReplacementPolicy.shouldIssue(
                thorHammer, List.of(new ItemStack(Material.NETHERITE_AXE))));
    }

    private static ClassItemDefinition passive(String id, Material material) {
        return ClassItemDefinition.simple(
                ClassItemId.of(TEST_CLASS, id),
                material.getKey().asString(),
                1,
                id,
                ClassItemPolicy.passiveSoulbound());
    }
}
