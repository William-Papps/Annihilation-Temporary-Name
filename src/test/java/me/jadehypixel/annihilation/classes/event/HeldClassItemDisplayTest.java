package me.jadehypixel.annihilation.classes.event;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemPolicy;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeldClassItemDisplayTest {
    private static final ClassId SCOUT = ClassId.of("scout");
    private static final ClassItemDefinition GRAPPLE = ClassItemDefinition.simple(
            ClassItemId.of(SCOUT, "grapple"),
            "minecraft:fishing_rod",
            1,
            "Grapple",
            ClassItemPolicy.standardSoulbound());

    @Test
    void hidesStatusForNonAbilityClassItems() {
        ClassItemDefinition sword = ClassItemDefinition.simple(
                ClassItemId.of(SCOUT, "sword"),
                "minecraft:wooden_sword",
                1,
                "Wooden Sword",
                ClassItemPolicy.passiveSoulbound());

        assertTrue(HeldClassItemDisplay.status(sword, Map.of()).isEmpty());
    }

    @Test
    void hidesStatusForUsableUtilityItems() {
        ClassItemDefinition compass = ClassItemDefinition.simple(
                ClassItemId.of(SCOUT, "nexus_compass"),
                "minecraft:compass",
                1,
                "Nexus Compass",
                ClassItemPolicy.utilitySoulbound());

        assertTrue(HeldClassItemDisplay.status(compass, Map.of()).isEmpty());
    }

    @Test
    void showsReadyForAbilityItemsWithoutCooldown() {
        assertEquals("Ready", plain(HeldClassItemDisplay.status(GRAPPLE, Map.of())));
    }

    @Test
    void roundsCooldownUpToWholeSeconds() {
        Optional<Component> status = HeldClassItemDisplay.status(
                GRAPPLE,
                Map.of("grapple", Duration.ofMillis(19_200)));

        assertEquals("20s", plain(status));
    }

    @Test
    void progressesAtOneSecondIntervals() {
        Optional<Component> status = HeldClassItemDisplay.status(
                GRAPPLE,
                Map.of("grapple", Duration.ofMillis(18_999)));

        assertEquals("19s", plain(status));
    }

    @Test
    void displaysTenthsBelowOneSecond() {
        Optional<Component> status = HeldClassItemDisplay.status(
                GRAPPLE,
                Map.of("grapple", Duration.ofMillis(420)));

        assertEquals("0.5s", plain(status));
    }

    @Test
    void doesNotBorrowAnotherAbilityItemsCooldown() {
        Optional<Component> status = HeldClassItemDisplay.status(
                GRAPPLE,
                Map.of("dash", Duration.ofSeconds(8)));

        assertEquals("Ready", plain(status));
    }

    private static String plain(Optional<Component> component) {
        return PlainTextComponentSerializer.plainText().serialize(component.orElseThrow());
    }
}
