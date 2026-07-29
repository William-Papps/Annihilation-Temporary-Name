package me.jadehypixel.annihilation.game;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;
import org.bukkit.Material;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Typed settings still consumed by the legacy match adapter during incremental extraction. */
public record GlobalGameplaySettings(
        int lobbyCapacity,
        int minimumPlayersPerTeam,
        int maximumNexusHealth,
        Material activeNexusMaterial,
        Material destroyedNexusMaterial,
        int killXp,
        int bowKillXp,
        int nexusDamageXp,
        int nexusDestroyXp,
        int winXp,
        Duration combatTag,
        int bossSpawnIntervalSeconds,
        double bossMaximumHealth,
        Duration fairyBlessingCooldown,
        Duration fairyReprieveCooldown,
        Duration fairyHasteCooldown,
        Duration fairyBowTargetImmunity,
        double fairyArmorHealthBonusPerPiece,
        double fairyArmorDamagePenaltyPerPiece,
        int phaseOneSeconds,
        int phaseTwoSeconds,
        int phaseThreeSeconds,
        int phaseFourSeconds,
        int phaseFiveSeconds,
        long fixedWorldTime,
        boolean arenaWeatherCycle,
        boolean lobbyWeatherCycle,
        int clearWeatherDurationSeconds,
        Map<String, Boolean> gameRules) {

    public GlobalGameplaySettings {
        Objects.requireNonNull(activeNexusMaterial, "activeNexusMaterial");
        Objects.requireNonNull(destroyedNexusMaterial, "destroyedNexusMaterial");
        Objects.requireNonNull(combatTag, "combatTag");
        Objects.requireNonNull(fairyBlessingCooldown, "fairyBlessingCooldown");
        Objects.requireNonNull(fairyReprieveCooldown, "fairyReprieveCooldown");
        Objects.requireNonNull(fairyHasteCooldown, "fairyHasteCooldown");
        Objects.requireNonNull(fairyBowTargetImmunity, "fairyBowTargetImmunity");
        gameRules = Map.copyOf(Objects.requireNonNull(gameRules, "gameRules"));
    }

    public static GlobalGameplaySettings from(ConfigurationSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        ConfigurationDocument lobby = snapshot.require("lobby.yml");
        ConfigurationDocument nexus = snapshot.require("nexus.yml");
        ConfigurationDocument progression = snapshot.require("progression.yml");
        ConfigurationDocument combat = snapshot.require("combat.yml");
        ConfigurationDocument shops = snapshot.require("shops.yml");
        ConfigurationDocument phases = snapshot.require("phases.yml");
        ConfigurationDocument gameplay = snapshot.require("gameplay.yml");
        String boss = "bosses.fairy-warlord.";
        String powers = boss + "powers.";
        return new GlobalGameplaySettings(
                lobby.integer("capacity"),
                lobby.integer("start.minimum-per-team"),
                nexus.integer("maximum-health"),
                material(nexus, "blocks.active"),
                material(nexus, "blocks.destroyed"),
                progression.integer("rewards.kill-xp"),
                progression.integer("rewards.bow-kill-xp"),
                nexus.integer("rewards.damage-xp"),
                nexus.integer("rewards.destroy-xp"),
                progression.integer("rewards.win-xp"),
                duration(combat, "tag.duration-seconds"),
                shops.integer(boss + "spawn-check-seconds"),
                shops.decimal(boss + "maximum-health"),
                duration(shops, powers + "blessing-cooldown-seconds"),
                duration(shops, powers + "reprieve-cooldown-seconds"),
                duration(shops, powers + "haste-cooldown-seconds"),
                duration(shops, powers + "bow-target-immunity-seconds"),
                shops.decimal(powers + "armor-health-bonus-per-piece"),
                shops.decimal(powers + "armor-damage-penalty-per-piece"),
                phases.integer("phases.phase-1.duration-seconds"),
                phases.integer("phases.phase-2.duration-seconds"),
                phases.integer("phases.phase-3.duration-seconds"),
                phases.integer("phases.phase-4.duration-seconds"),
                phases.integer("phases.phase-5.duration-seconds"),
                gameplay.integer("worlds.arena.fixed-time"),
                gameplay.bool("worlds.arena.weather-cycle"),
                gameplay.bool("worlds.lobby.weather-cycle"),
                gameplay.integer("worlds.clear-weather-duration-seconds"),
                booleanMap(gameplay, "worlds.game-rules"));
    }

    public int phaseDurationSeconds(GamePhase phase) {
        return switch (Objects.requireNonNull(phase, "phase")) {
            case PHASE_1 -> phaseOneSeconds;
            case PHASE_2 -> phaseTwoSeconds;
            case PHASE_3 -> phaseThreeSeconds;
            case PHASE_4 -> phaseFourSeconds;
            case PHASE_5 -> phaseFiveSeconds;
        };
    }

    private static Duration duration(ConfigurationDocument document, String path) {
        double seconds = document.decimal(path);
        return Duration.ofNanos(Math.round(seconds * 1_000_000_000.0D));
    }

    private static Material material(ConfigurationDocument document, String path) {
        Material material = Material.matchMaterial(document.text(path));
        if (material == null || !material.isBlock()) {
            throw new IllegalArgumentException("Expected a block material at "
                    + document.spec().path() + ":" + path);
        }
        return material;
    }

    private static Map<String, Boolean> booleanMap(ConfigurationDocument document, String path) {
        Object value = document.value(path).orElseThrow(() ->
                new IllegalArgumentException("Missing configuration section "
                        + document.spec().path() + ":" + path));
        if (!(value instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("Expected a section at "
                    + document.spec().path() + ":" + path);
        }
        Map<String, Boolean> values = new LinkedHashMap<>();
        map.forEach((key, entry) -> {
            if (!(entry instanceof Boolean bool)) {
                throw new IllegalArgumentException("Expected a boolean at "
                        + document.spec().path() + ":" + path + "." + key);
            }
            values.put(String.valueOf(key), bool);
        });
        return values;
    }
}
