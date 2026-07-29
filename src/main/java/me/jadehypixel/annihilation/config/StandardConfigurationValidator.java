package me.jadehypixel.annihilation.config;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.game.GlobalGameplaySettings;
import me.jadehypixel.annihilation.game.WorldEnvironmentSettings;
import me.jadehypixel.annihilation.game.hosted.HostedGameSettings;
import me.jadehypixel.annihilation.game.hosted.HostedModifierSettings;
import me.jadehypixel.annihilation.game.routing.PublicGameRoutingSettings;
import me.jadehypixel.annihilation.map.MapConfigurationSettings;
import me.jadehypixel.annihilation.presentation.ServerPresentationSettings;
import me.jadehypixel.annihilation.rank.RankProgressionSettings;
import me.jadehypixel.annihilation.scoreboard.ScoreboardSettings;
import me.jadehypixel.annihilation.boss.BossSystemSettings;
import me.jadehypixel.annihilation.boss.item.BossItemSettings;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Validates shared numeric ranges, ids, menu bounds and class/map cross-references. */
final class StandardConfigurationValidator implements ConfigurationValidator {
    private static final Pattern REGISTRY_KEY = Pattern.compile("[a-z0-9._-]+:[a-z0-9/._-]+");
    private static final Set<String> UNLOCK_TYPES = Set.of("default", "rank", "xp", "rank-or-xp");

    @Override
    public void validate(ConfigurationSnapshot candidate, List<ConfigurationProblem> problems) {
        positiveInteger(candidate, "lobby.yml", "capacity", problems);
        positiveInteger(candidate, "lobby.yml", "start.minimum-per-team", problems);
        positive(candidate, "lobby.yml", "start.countdown-seconds", problems);
        positiveInteger(candidate, "nexus.yml", "maximum-health", problems);
        nonNegative(candidate, "combat.yml", "tag.duration-seconds", problems);
        positive(candidate, "combat.yml",
                "combat-logout.lifetime-seconds", problems);
        nonNegative(candidate, "combat.yml",
                "combat-logout.restricted-rejoin.enemy-nexus-radius",
                problems);
        probability(candidate, "combat.yml", "shields.damage-reduction", problems);
        bounded(candidate, "combat.yml", "shields.horizontal-angle-degrees", 0.0D, 180.0D, problems);
        positive(candidate, "shops.yml", "bosses.fairy-warlord.maximum-health", problems);
        validatePhases(candidate.require("phases.yml"), problems);
        validateClasses(candidate, problems);
        validateMenus(candidate, problems);
        validateMapReferences(candidate, problems);
        validateTypedAggregates(candidate, problems);
    }

    private static void validateTypedAggregates(
            ConfigurationSnapshot candidate, List<ConfigurationProblem> problems) {
        try {
            GlobalGameplaySettings.from(candidate);
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error("<bundle>", "gameplay",
                    "Global settings are inconsistent: " + exception.getMessage()));
        }
        try {
            me.jadehypixel.annihilation.combat.logout.CombatLogoutSettings
                    .from(candidate);
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error(
                    "combat.yml", "combat-logout",
                    "Combat logout settings are inconsistent: "
                            + exception.getMessage()));
        }
        try {
            WorldEnvironmentSettings.from(candidate);
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error("<bundle>", "worlds.environment",
                    "World environment settings are inconsistent: "
                            + exception.getMessage()));
        }
        try {
            MapConfigurationSettings.from(candidate);
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error("<bundle>", "maps",
                    "Map settings are inconsistent: " + exception.getMessage()));
        }
        try {
            ServerPresentationSettings.from(candidate);
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error(
                    "config.yml",
                    "server",
                    "Server presentation settings are inconsistent: "
                            + exception.getMessage()));
        }
        try {
            ScoreboardSettings.from(candidate);
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error(
                    "config.yml",
                    "scoreboard",
                    "Scoreboard settings are inconsistent: "
                            + exception.getMessage()));
        }
        try {
            PublicGameRoutingSettings.from(candidate);
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error(
                    "<bundle>",
                    "public-games",
                    "Public routing settings are inconsistent: "
                            + exception.getMessage()));
        }
        try {
            HostedGameSettings.from(candidate);
            HostedModifierSettings.from(candidate);
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error(
                    "config.yml",
                    "hosted-games",
                    "Hosted game settings are inconsistent: "
                            + exception.getMessage()));
        }
        try {
            RankProgressionSettings.from(candidate);
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error("<bundle>", "rank-xp",
                    "Rank progression settings are inconsistent: " + exception.getMessage()));
        }
        try {
            BossSystemSettings.from(candidate);
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error("<bundle>", "boss-system",
                    "Boss settings are inconsistent: " + exception.getMessage()));
        }
        try {
            BossItemSettings.from(candidate);
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error("<bundle>", "boss-items",
                    "Boss item settings are inconsistent: " + exception.getMessage()));
        }
    }

    private static void validatePhases(ConfigurationDocument document, List<ConfigurationProblem> problems) {
        Object value = document.value("phases").orElse(null);
        if (!(value instanceof Map<?, ?> phases) || phases.isEmpty()) {
            problems.add(ConfigurationProblem.error(document.spec().path(), "phases",
                    "At least one phase is required"));
            return;
        }
        Set<Integer> orders = new HashSet<>();
        phases.forEach((id, phaseValue) -> {
            String prefix = "phases." + id;
            if (!(phaseValue instanceof Map<?, ?> phase)) {
                problems.add(ConfigurationProblem.error(document.spec().path(), prefix,
                        "Expected a phase section"));
                return;
            }
            Integer order = exactInteger(phase.get("order"));
            if (order == null || order < 1) {
                problems.add(ConfigurationProblem.error(document.spec().path(), prefix + ".order",
                        "Expected a positive integer"));
            } else if (!orders.add(order)) {
                problems.add(ConfigurationProblem.error(document.spec().path(), prefix + ".order",
                        "Phase order " + order + " is duplicated"));
            }
            if (!positiveNumber(phase.get("duration-seconds"))) {
                problems.add(ConfigurationProblem.error(document.spec().path(), prefix + ".duration-seconds",
                        "Expected a finite number greater than zero"));
            }
            if (!nonNegativeNumber(phase.get("nexus-damage-multiplier"))) {
                problems.add(ConfigurationProblem.error(document.spec().path(),
                        prefix + ".nexus-damage-multiplier",
                        "Expected a finite non-negative number"));
            }
        });
    }

    private static void validateClasses(ConfigurationSnapshot candidate, List<ConfigurationProblem> problems) {
        for (ClassId classId : OfficialClassIds.ALL) {
            String file = "classes/" + classId.value() + ".yml";
            ConfigurationDocument document = candidate.require(file);
            requireBoolean(document, "enabled", problems);
            requireNonblank(document, "metadata.display-name", problems);
            registryKey(document, "metadata.icon", problems);
            requireNonblank(document, "metadata.description", problems);
            String unlock = text(document, "unlock.type", problems);
            if (unlock == null || !UNLOCK_TYPES.contains(unlock)) {
                problems.add(ConfigurationProblem.error(file, "unlock.type",
                        "Expected one of " + UNLOCK_TYPES));
                continue;
            }
            if (unlock.equals("rank") || unlock.equals("rank-or-xp")) {
                positiveInteger(candidate, file, "unlock.rank-points", problems);
            }
            if (unlock.equals("xp") || unlock.equals("rank-or-xp")) {
                positiveInteger(candidate, file, "unlock.xp", problems);
            }
        }
    }

    private static void validateMenus(ConfigurationSnapshot candidate, List<ConfigurationProblem> problems) {
        candidate.documents().forEach((file, document) -> {
            if (!file.startsWith("menus/")) {
                return;
            }
            int rows;
            try {
                rows = document.integer("rows");
            } catch (IllegalArgumentException exception) {
                problems.add(ConfigurationProblem.error(file, "rows", exception.getMessage()));
                return;
            }
            if (rows < 1 || rows > 6) {
                problems.add(ConfigurationProblem.error(file, "rows", "Expected an integer from 1 to 6"));
                return;
            }
            int size = rows * 9;
            validateSlots(file, "content-slots", document.value("content-slots").orElse(null), size, problems);
            validateSlots(file, "reward-slots", document.value("reward-slots").orElse(null), size, problems);
            validateSlots(file, "spell-slots", document.value("spell-slots").orElse(null), size, problems);
        });
    }

    private static void validateSlots(
            String file, String path, Object value, int size, List<ConfigurationProblem> problems) {
        if (value == null) {
            return;
        }
        if (!(value instanceof List<?> slots)) {
            problems.add(ConfigurationProblem.error(file, path, "Expected a list of inventory slots"));
            return;
        }
        Set<Integer> unique = new HashSet<>();
        for (Object slotValue : slots) {
            Integer slot = exactInteger(slotValue);
            if (slot == null || slot < 0 || slot >= size) {
                problems.add(ConfigurationProblem.error(file, path,
                        "Slot " + slotValue + " is outside inventory size " + size));
            } else if (!unique.add(slot)) {
                problems.add(ConfigurationProblem.error(file, path, "Slot " + slot + " is duplicated"));
            }
        }
    }

    private static void validateMapReferences(ConfigurationSnapshot candidate, List<ConfigurationProblem> problems) {
        ConfigurationDocument maps = candidate.require("maps.yml");
        String defaultMap = text(maps, "default-map", problems);
        if (defaultMap == null) {
            return;
        }
        String referencePath = "maps." + defaultMap + ".file";
        String file = text(maps, referencePath, problems);
        if (file != null && !candidate.documents().containsKey(file)) {
            problems.add(ConfigurationProblem.error("maps.yml", referencePath,
                    "Referenced map configuration does not exist: " + file));
        }
        String lobbyDefault = text(candidate.require("lobby.yml"), "map-voting.default-map", problems);
        if (lobbyDefault != null && maps.value("maps." + lobbyDefault).isEmpty()) {
            problems.add(ConfigurationProblem.error("lobby.yml", "map-voting.default-map",
                    "Referenced map is not registered in maps.yml: " + lobbyDefault));
        }
    }

    private static void positiveInteger(
            ConfigurationSnapshot candidate, String file, String path, List<ConfigurationProblem> problems) {
        ConfigurationDocument document = candidate.require(file);
        try {
            if (document.integer(path) < 1) {
                problems.add(ConfigurationProblem.error(file, path, "Expected a positive integer"));
            }
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error(file, path, exception.getMessage()));
        }
    }

    private static void positive(
            ConfigurationSnapshot candidate, String file, String path, List<ConfigurationProblem> problems) {
        validateNumber(candidate.require(file), path, 0.0D, false, Double.POSITIVE_INFINITY, problems);
    }

    private static void nonNegative(
            ConfigurationSnapshot candidate, String file, String path, List<ConfigurationProblem> problems) {
        validateNumber(candidate.require(file), path, 0.0D, true, Double.POSITIVE_INFINITY, problems);
    }

    private static void probability(
            ConfigurationSnapshot candidate, String file, String path, List<ConfigurationProblem> problems) {
        bounded(candidate, file, path, 0.0D, 1.0D, problems);
    }

    private static void bounded(ConfigurationSnapshot candidate, String file, String path,
            double minimum, double maximum, List<ConfigurationProblem> problems) {
        validateNumber(candidate.require(file), path, minimum, true, maximum, problems);
    }

    private static void validateNumber(ConfigurationDocument document, String path,
            double minimum, boolean includeMinimum, double maximum, List<ConfigurationProblem> problems) {
        try {
            double value = document.decimal(path);
            boolean below = includeMinimum ? value < minimum : value <= minimum;
            if (below || value > maximum) {
                problems.add(ConfigurationProblem.error(document.spec().path(), path,
                        "Expected " + (includeMinimum ? "a value from " : "a value greater than ")
                                + minimum + (Double.isFinite(maximum) ? " to " + maximum : "")));
            }
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error(document.spec().path(), path, exception.getMessage()));
        }
    }

    private static void requireBoolean(
            ConfigurationDocument document, String path, List<ConfigurationProblem> problems) {
        try {
            document.bool(path);
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error(document.spec().path(), path, exception.getMessage()));
        }
    }

    private static void requireNonblank(
            ConfigurationDocument document, String path, List<ConfigurationProblem> problems) {
        String value = text(document, path, problems);
        if (value != null && value.isBlank()) {
            problems.add(ConfigurationProblem.error(document.spec().path(), path, "Value must not be blank"));
        }
    }

    private static void registryKey(
            ConfigurationDocument document, String path, List<ConfigurationProblem> problems) {
        String value = text(document, path, problems);
        if (value != null && !REGISTRY_KEY.matcher(value).matches()) {
            problems.add(ConfigurationProblem.error(document.spec().path(), path,
                    "Expected a namespaced registry key such as minecraft:stone"));
        }
    }

    private static String text(
            ConfigurationDocument document, String path, List<ConfigurationProblem> problems) {
        try {
            return document.text(path);
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error(document.spec().path(), path, exception.getMessage()));
            return null;
        }
    }

    private static Integer exactInteger(Object value) {
        if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
            return null;
        }
        int integer = number.intValue();
        return Double.compare(number.doubleValue(), integer) == 0 ? integer : null;
    }

    private static boolean positiveNumber(Object value) {
        return value instanceof Number number
                && Double.isFinite(number.doubleValue())
                && number.doubleValue() > 0.0D;
    }

    private static boolean nonNegativeNumber(Object value) {
        return value instanceof Number number
                && Double.isFinite(number.doubleValue())
                && number.doubleValue() >= 0.0D;
    }
}
