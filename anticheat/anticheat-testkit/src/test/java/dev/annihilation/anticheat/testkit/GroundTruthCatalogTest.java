package dev.annihilation.anticheat.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

class GroundTruthCatalogTest {
    @Test
    void legitimateAndCheatDatasetsRemainStrictlySeparatedAndUnique() {
        var legitimate = GroundTruthCatalog.legitimateMovement();
        var cheats = GroundTruthCatalog.movementCheats();
        assertTrue(legitimate.size() >= 50);
        assertEquals(legitimate.size(), new HashSet<>(legitimate.stream().map(value -> value.id()).toList()).size());
        assertEquals(cheats.size(), new HashSet<>(cheats.stream().map(value -> value.id()).toList()).size());
        assertTrue(legitimate.stream().allMatch(value -> value.dataset() == GroundTruthCatalog.Dataset.LEGITIMATE));
        assertTrue(cheats.stream().allMatch(value -> value.dataset() == GroundTruthCatalog.Dataset.SYNTHETIC_CHEAT));
    }

    @Test
    void combatAndMiningCompletionGateScenariosCannotDisappear() {
        assertTrue(GroundTruthCatalog.combat().stream().anyMatch(value -> value.id().equals("clearly_excessive_reach")));
        assertTrue(GroundTruthCatalog.combat().stream().anyMatch(value -> value.id().equals("ability_generated_damage")));
        assertTrue(GroundTruthCatalog.mining().stream().anyMatch(value -> value.id().equals("finish_dig_too_early")));
        assertTrue(GroundTruthCatalog.mining().stream().anyMatch(value -> value.id().equals("resource_regeneration_during_mining")));
    }
}
