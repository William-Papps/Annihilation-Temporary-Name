package me.jadehypixel.annihilation.config;

import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Validates strict MiniMessage syntax and the placeholder contract of shipped messages. */
final class MessageConfigurationValidator implements ConfigurationValidator {
    private static final Pattern OPEN_TAG = Pattern.compile("<([!a-zA-Z0-9_-]+)(?=[:>])");
    private static final Set<String> BUILT_IN_TAGS = Set.of(
            "black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple", "gold", "gray",
            "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white",
            "b", "bold", "i", "italic", "u", "underlined", "st", "strikethrough", "obf", "obfuscated",
            "reset", "newline", "br", "hover", "click", "insertion", "font", "keybind", "translatable",
            "lang", "score", "selector", "rainbow", "gradient", "transition", "shadow", "shadow_color");
    private static final Map<String, Set<String>> PLACEHOLDERS = schemas();
    private final MiniMessage miniMessage = MiniMessage.builder().strict(true).build();

    @Override
    public void validate(ConfigurationSnapshot candidate, List<ConfigurationProblem> problems) {
        ConfigurationDocument document = candidate.require("messages.yml");
        Map<String, Object> leaves = new HashMap<>();
        flatten("", document.values(), leaves);
        leaves.forEach((path, value) -> {
            if (path.equals("config-version")) {
                return;
            }
            if (!(value instanceof String template)) {
                problems.add(ConfigurationProblem.error("messages.yml", path,
                        "Every message must be text; use an empty string to disable it"));
                return;
            }
            if (template.isEmpty()) {
                return;
            }
            try {
                miniMessage.deserialize(template);
            } catch (RuntimeException exception) {
                problems.add(ConfigurationProblem.error("messages.yml", path,
                        "Invalid MiniMessage: " + exception.getMessage()));
                return;
            }
            validatePlaceholders(path, template, problems);
        });
    }

    private static void validatePlaceholders(
            String path, String template, List<ConfigurationProblem> problems) {
        Set<String> allowed = new HashSet<>(PLACEHOLDERS.getOrDefault(path, Set.of()));
        if (!path.equals("prefix")) {
            allowed.add("prefix");
        }
        Matcher matcher = OPEN_TAG.matcher(template);
        while (matcher.find()) {
            String tag = matcher.group(1).toLowerCase();
            if (tag.startsWith("!")) {
                tag = tag.substring(1);
            }
            if (!BUILT_IN_TAGS.contains(tag) && !allowed.contains(tag)) {
                problems.add(ConfigurationProblem.error("messages.yml", path,
                        "Placeholder <" + tag + "> is not allowed for this message"));
            }
        }
    }

    private static Map<String, Set<String>> schemas() {
        Map<String, Set<String>> schemas = new HashMap<>();
        schemas.put("configuration.reload-success", Set.of("revision"));
        schemas.put("configuration.reload-problem", Set.of("file", "path", "problem"));
        schemas.put("configuration.validate-success", Set.of("categories"));
        schemas.put("configuration.status", Set.of("revision", "files"));
        schemas.put("match.countdown", Set.of("seconds"));
        schemas.put("match.winner", Set.of("team"));
        schemas.put("nexus.damaged", Set.of("team", "player"));
        schemas.put("nexus.destroyed", Set.of("team", "player"));
        schemas.put("status.countdown", Set.of("seconds"));
        schemas.put("status.phase", Set.of("phase", "time"));
        schemas.put("rank.rank-up-private", Set.of("old_rank", "new_rank"));
        schemas.put("rank.rank-up-subtitle", Set.of("old_rank", "new_rank"));
        schemas.put("rank.main-rank-global", Set.of("player", "new_rank"));
        schemas.put("rank.annihilator-global", Set.of("player"));
        return Map.copyOf(schemas);
    }

    private static void flatten(String prefix, Map<String, Object> values, Map<String, Object> output) {
        values.forEach((key, value) -> {
            String path = prefix.isEmpty() ? key : prefix + "." + key;
            if (value instanceof Map<?, ?> map) {
                Map<String, Object> child = new HashMap<>();
                map.forEach((childKey, childValue) -> child.put(String.valueOf(childKey), childValue));
                flatten(path, child, output);
            } else {
                output.put(path, value);
            }
        });
    }
}
