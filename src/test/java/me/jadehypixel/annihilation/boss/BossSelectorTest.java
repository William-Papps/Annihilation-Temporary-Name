package me.jadehypixel.annihilation.boss;

import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class BossSelectorTest {
    private final BossSelector selector = new BossSelector();
    private final List<BossDefinition> definitions = List.of(
            definition(BossType.FIRWEN),
            definition(BossType.CELARIEL),
            definition(BossType.THE_WITHER));

    @Test
    void excludesPreviousWhenAlternativesAreEnabled() {
        BossType selected = selector.select(
                definitions, BossType.FIRWEN, true, new Random(1L)).orElseThrow();

        assertNotEquals(BossType.FIRWEN, selected);
    }

    @Test
    void permitsOnlyEnabledCandidateEvenWhenItWasPrevious() {
        BossDefinition only = definition(BossType.CELARIEL);

        assertEquals(BossType.CELARIEL, selector.select(
                List.of(only), BossType.CELARIEL, true, new Random(1L)).orElseThrow());
    }

    private static BossDefinition definition(BossType type) {
        return new BossDefinition(type, true, 1, EntityType.IRON_GOLEM, 500.0D);
    }
}
