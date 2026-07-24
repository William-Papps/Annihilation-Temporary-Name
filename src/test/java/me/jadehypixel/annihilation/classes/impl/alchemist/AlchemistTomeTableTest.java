package me.jadehypixel.annihilation.classes.impl.alchemist;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlchemistTomeTableTest {
    private static final AlchemistSettings.TomeWeights WIKI_WEIGHTS =
            new AlchemistSettings.TomeWeights(32, 28, 15, 7, 3, 15);

    @Test
    void mapsEveryOfficialWeightedBoundary() {
        assertEquals(AlchemistTomeTable.TomeTier.VERY_COMMON,
                AlchemistTomeTable.tierFor(0, WIKI_WEIGHTS));
        assertEquals(AlchemistTomeTable.TomeTier.VERY_COMMON,
                AlchemistTomeTable.tierFor(31, WIKI_WEIGHTS));
        assertEquals(AlchemistTomeTable.TomeTier.COMMON,
                AlchemistTomeTable.tierFor(32, WIKI_WEIGHTS));
        assertEquals(AlchemistTomeTable.TomeTier.UNCOMMON,
                AlchemistTomeTable.tierFor(60, WIKI_WEIGHTS));
        assertEquals(AlchemistTomeTable.TomeTier.RARE,
                AlchemistTomeTable.tierFor(75, WIKI_WEIGHTS));
        assertEquals(AlchemistTomeTable.TomeTier.EXTREMELY_RARE,
                AlchemistTomeTable.tierFor(82, WIKI_WEIGHTS));
        assertEquals(AlchemistTomeTable.TomeTier.JUNK,
                AlchemistTomeTable.tierFor(85, WIKI_WEIGHTS));
        assertEquals(AlchemistTomeTable.TomeTier.JUNK,
                AlchemistTomeTable.tierFor(99, WIKI_WEIGHTS));
    }

    @Test
    void gatesOnlyGunpowderUntilPhaseFour() {
        List<Material> early = AlchemistTomeTable.choices(
                AlchemistTomeTable.TomeTier.EXTREMELY_RARE, false);
        List<Material> late = AlchemistTomeTable.choices(
                AlchemistTomeTable.TomeTier.EXTREMELY_RARE, true);

        assertEquals(List.of(Material.BLAZE_POWDER), early);
        assertTrue(late.contains(Material.BLAZE_POWDER));
        assertTrue(late.contains(Material.GUNPOWDER));
        assertFalse(early.contains(Material.GUNPOWDER));
    }
}
