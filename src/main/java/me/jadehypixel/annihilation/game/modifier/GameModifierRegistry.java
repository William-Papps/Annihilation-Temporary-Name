package me.jadehypixel.annihilation.game.modifier;

import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.game.hosted.HostedModifierSettings;
import me.jadehypixel.annihilation.game.instance.GameCategory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Immutable lookup registry; new modifiers do not change Hosted orchestration. */
public final class GameModifierRegistry {
    public static final GameModifierId DOUBLE_NEXUS_DAMAGE_PHASE_5 =
            new GameModifierId("double_nexus_damage_phase_5");
    public static final GameModifierId PHASE_5_NEXUS_BLEED =
            new GameModifierId("phase_5_nexus_bleed");

    private final Map<GameModifierId, GameModifierDefinition> definitions;

    public GameModifierRegistry(List<GameModifierDefinition> definitions) {
        Map<GameModifierId, GameModifierDefinition> indexed =
                new LinkedHashMap<>();
        for (GameModifierDefinition definition :
                List.copyOf(Objects.requireNonNull(
                        definitions, "definitions"))) {
            if (indexed.putIfAbsent(
                    definition.id(), definition) != null) {
                throw new IllegalArgumentException(
                        "Duplicate modifier ID: " + definition.id());
            }
        }
        this.definitions = Map.copyOf(indexed);
    }

    public static GameModifierRegistry standard() {
        return standard(new HostedModifierSettings(
                true, 2.0D, true,
                java.time.Duration.ofSeconds(120), 1));
    }

    public static GameModifierRegistry standard(
            HostedModifierSettings settings
    ) {
        HostedModifierSettings checked = Objects.requireNonNull(
                settings, "settings");
        List<GameModifierDefinition> definitions =
                new java.util.ArrayList<>();
        if (checked.doubleDamageEnabled()) {
            definitions.add(new GameModifierDefinition(
                        DOUBLE_NEXUS_DAMAGE_PHASE_5,
                        "Double Nexus Damage at Phase 5",
                        "Player Nexus attacks deal double damage from Phase 5.",
                        java.util.Set.of(GameCategory.HOSTED),
                        false,
                        (phase, damage) ->
                                phase.isAtLeast(GamePhase.PHASE_5)
                                        ? Math.toIntExact(Math.round(
                                        damage * checked
                                                .phaseFiveDamageMultiplier()))
                                        : damage,
                        false));
        }
        if (checked.bleedEnabled()) {
            definitions.add(new GameModifierDefinition(
                        PHASE_5_NEXUS_BLEED,
                        "Phase 5 Nexus Bleed",
                        "Every living Nexus loses one HP every two minutes "
                                + "from Phase 5.",
                        java.util.Set.of(GameCategory.HOSTED),
                        false,
                        (phase, damage) -> damage,
                        true));
        }
        return new GameModifierRegistry(definitions);
    }

    public Optional<GameModifierDefinition> find(GameModifierId id) {
        return Optional.ofNullable(definitions.get(
                Objects.requireNonNull(id, "id")));
    }

    public GameModifierDefinition require(GameModifierId id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException(
                "Unknown modifier ID: " + id));
    }

    public List<GameModifierDefinition> all() {
        return definitions.values().stream().toList();
    }
}
