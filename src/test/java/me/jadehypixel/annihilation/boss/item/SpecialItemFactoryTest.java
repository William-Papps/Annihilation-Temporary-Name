package me.jadehypixel.annihilation.boss.item;

import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpecialItemFactoryTest {
    private SpecialItemTagger tagger;
    private SpecialItemFactory factory;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        Plugin plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        SpecialItemRegistry registry = new SpecialItemRegistry();
        tagger = new SpecialItemTagger(plugin);
        factory = new SpecialItemFactory(plugin, registry, tagger);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void createsUnsafeEnchantmentsAndStablePdcIdentity() {
        ItemStack helmet = factory.create(SpecialItemId.HELMET_OF_EXTINGUISHMENT);
        assertEquals(5, helmet.getEnchantmentLevel(Enchantment.PROTECTION));
        assertEquals(5, helmet.getEnchantmentLevel(Enchantment.MENDING));
        assertEquals(SpecialItemId.HELMET_OF_EXTINGUISHMENT,
                tagger.identify(helmet).orElseThrow());
    }

    @Test
    void createsExactCustomPotionDurations() {
        PotionMeta strength = (PotionMeta) factory.create(
                SpecialItemId.SPLASH_POTION_OF_STRENGTH).getItemMeta();
        assertEquals(3600, strength.getCustomEffects().stream()
                .filter(effect -> effect.getType().equals(PotionEffectType.STRENGTH))
                .findFirst().orElseThrow().getDuration());

        PotionMeta haste = (PotionMeta) factory.create(
                SpecialItemId.POTION_OF_HASTE).getItemMeta();
        var effect = haste.getCustomEffects().stream().findFirst().orElseThrow();
        assertEquals(PotionEffectType.HASTE, effect.getType());
        assertEquals(600, effect.getDuration());
        assertEquals(1, effect.getAmplifier());
    }

    @Test
    void everyFactoryCallProducesAUniqueNonStackingInstance() {
        ItemStack first = factory.create(SpecialItemId.DOOMCARVER);
        ItemStack second = factory.create(SpecialItemId.DOOMCARVER);
        assertTrue(tagger.is(first, SpecialItemId.DOOMCARVER));
        assertTrue(tagger.is(second, SpecialItemId.DOOMCARVER));
        org.junit.jupiter.api.Assertions.assertFalse(first.isSimilar(second));
    }
}
