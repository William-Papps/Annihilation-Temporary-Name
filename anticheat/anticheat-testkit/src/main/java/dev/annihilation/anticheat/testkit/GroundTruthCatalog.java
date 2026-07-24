package dev.annihilation.anticheat.testkit;

import dev.annihilation.anticheat.common.check.CheckResult;
import java.util.List;

/**
 * Externally defined coverage contract. Entries without a captured JSONL fixture remain an explicit
 * completion-gate failure; tests may not silently redefine expected behavior to fit a detector.
 */
public final class GroundTruthCatalog {
    private GroundTruthCatalog() { }

    public static List<Scenario> legitimateMovement() {
        return List.of(
                legitimate("standing_still"), legitimate("walking"), legitimate("sprinting"),
                legitimate("sprint_jumping"), legitimate("repeated_jumping"), legitimate("sneaking"),
                legitimate("edge_movement"), legitimate("stairs"), legitimate("slabs"),
                legitimate("fences_and_walls"), legitimate("doors_and_trapdoors"), legitimate("ice"),
                legitimate("packed_ice"), legitimate("blue_ice"), legitimate("slime"),
                legitimate("honey"), legitimate("soul_sand"), legitimate("water"), legitimate("lava"),
                legitimate("swimming"), legitimate("climbing"), legitimate("cobwebs"),
                legitimate("scaffolding"), legitimate("falling"), legitimate("fall_damage"),
                legitimate("knockback"), legitimate("explosions"), legitimate("teleports"),
                legitimate("respawns"), legitimate("chunk_borders"), legitimate("world_changes"),
                legitimate("lag_spikes"), legitimate("packet_bursts"), legitimate("high_latency"),
                legitimate("variable_latency"), legitimate("low_tps"),
                legitimate("acrobat_double_jump"), legitimate("assassin_leap"),
                legitimate("dasher_blink"), legitimate("scout_grapple"),
                legitimate("scorpio_ally_launch_and_pull"), legitimate("swapper_swap"),
                legitimate("tank_shield_charge"), legitimate("wizard_launch"),
                legitimate("riftwalker_teleport"), legitimate("transporter_portal"),
                legitimate("vampire_dispatch"), legitimate("defender_recall"),
                legitimate("ninja_knockback"), legitimate("hunter_knockback"),
                legitimate("launch_pad_or_forced_movement"));
    }

    public static List<Scenario> movementCheats() {
        return List.of(cheat("sustained_speed"), cheat("low_height_flight"), cheat("vertical_flight"),
                cheat("deterministic_no_slow"), cheat("timer"), cheat("velocity_modification"),
                cheat("invalid_climbing"), cheat("invalid_fluid_movement"), cheat("impossible_step"),
                cheat("ground_spoofing"));
    }

    public static List<Scenario> combat() {
        return List.of(cheat("clearly_excessive_reach"), legitimate("borderline_reach"),
                cheat("attack_through_wall"), cheat("attack_invalid_entity"),
                legitimate("legal_high_latency_attack"), legitimate("legal_sprint_hit"),
                legitimate("legal_knockback_interaction"), legitimate("teleport_adjacent_attack"),
                legitimate("fast_moving_target"), legitimate("ability_generated_damage"));
    }

    public static List<Scenario> mining() {
        return List.of(cheat("finish_dig_too_early"), cheat("break_without_start"),
                cheat("multiple_targets_simultaneously"), legitimate("tool_swap_ambiguous"),
                legitimate("legal_efficiency_tool"), legitimate("legal_haste"),
                legitimate("legal_class_modifier"), legitimate("legal_instant_break"),
                legitimate("high_latency_mining"), legitimate("low_tps_mining"),
                legitimate("resource_regeneration_during_mining"));
    }

    private static Scenario legitimate(String id) {
        return new Scenario(Dataset.LEGITIMATE, id, CheckResult.VALID,
                "No meaningful sustained evidence; unsupported or uncertain reconstruction must be INCONCLUSIVE");
    }

    private static Scenario cheat(String id) {
        return new Scenario(Dataset.SYNTHETIC_CHEAT, id, CheckResult.SUSPICIOUS,
                "Repeated deterministic trace must create experimental evidence");
    }

    public enum Dataset { LEGITIMATE, SYNTHETIC_CHEAT }

    public record Scenario(Dataset dataset, String id, CheckResult expected,
                           String acceptanceRule) { }
}
