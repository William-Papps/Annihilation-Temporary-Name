package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Immutable registry of configured map templates, including disabled entries. */
public final class MapTemplateRegistry {
    private final Map<String, MapTemplate> templates;
    private final String defaultMapId;

    public MapTemplateRegistry(List<MapTemplate> templates, String defaultMapId) {
        LinkedHashMap<String, MapTemplate> indexed = new LinkedHashMap<>();
        for (MapTemplate template : Objects.requireNonNull(templates, "templates")) {
            MapTemplate checked = Objects.requireNonNull(template, "template");
            if (indexed.put(checked.id(), checked) != null) {
                throw new IllegalArgumentException(
                        "Duplicate map template ID " + checked.id());
            }
        }
        if (indexed.isEmpty()) {
            throw new IllegalArgumentException("At least one map template is required");
        }
        this.defaultMapId = Objects.requireNonNull(defaultMapId, "defaultMapId").trim();
        MapTemplate selected = indexed.get(this.defaultMapId);
        if (selected == null) {
            throw new IllegalArgumentException(
                    "Default map template is not registered: " + this.defaultMapId);
        }
        if (!selected.enabled()) {
            throw new IllegalArgumentException(
                    "Default map template is disabled: " + this.defaultMapId);
        }
        this.templates = Map.copyOf(indexed);
    }

    public static MapTemplateRegistry from(ConfigurationSnapshot snapshot) {
        ConfigurationSnapshot checked = Objects.requireNonNull(snapshot, "snapshot");
        ConfigurationDocument registry = checked.require("maps.yml");
        Object configuredValue = registry.value("maps").orElseThrow(() ->
                new IllegalArgumentException("maps.yml has no maps section"));
        if (!(configuredValue instanceof Map<?, ?> configured) || configured.isEmpty()) {
            throw new IllegalArgumentException("maps.yml maps must be a non-empty section");
        }

        List<MapTemplate> templates = configured.entrySet().stream()
                .map(entry -> configuredTemplate(checked, entry))
                .toList();
        return new MapTemplateRegistry(templates, registry.text("default-map"));
    }

    public Optional<MapTemplate> find(String id) {
        return Optional.ofNullable(templates.get(Objects.requireNonNull(id, "id")));
    }

    public MapTemplate require(String id) {
        return find(id).orElseThrow(() ->
                new IllegalArgumentException("Unknown map template " + id));
    }

    public MapTemplate requireAvailable(String id) {
        MapTemplate template = require(id);
        if (!template.enabled()) {
            throw new IllegalStateException("Map template is disabled: " + id);
        }
        return template;
    }

    public MapTemplate defaultTemplate() {
        return requireAvailable(defaultMapId);
    }

    public List<MapTemplate> all() {
        return templates.values().stream()
                .sorted(java.util.Comparator.comparing(MapTemplate::id))
                .toList();
    }

    public List<MapTemplate> available() {
        return all().stream().filter(MapTemplate::enabled).toList();
    }

    public String defaultMapId() {
        return defaultMapId;
    }

    private static MapTemplate configuredTemplate(
            ConfigurationSnapshot snapshot,
            Map.Entry<?, ?> entry
    ) {
        String id = String.valueOf(entry.getKey());
        if (!(entry.getValue() instanceof Map<?, ?> values)) {
            throw new IllegalArgumentException(
                    "maps.yml map entry must be a section: " + id);
        }
        Object enabledValue = values.get("enabled");
        Object fileValue = values.get("file");
        if (!(enabledValue instanceof Boolean enabled)) {
            throw new IllegalArgumentException(
                    "maps.yml maps." + id + ".enabled must be boolean");
        }
        if (!(fileValue instanceof String file)) {
            throw new IllegalArgumentException(
                    "maps.yml maps." + id + ".file must be text");
        }
        ConfigurationDocument map = snapshot.require(file);
        GameMapDefinition definition = MapConfigurationSettings.mapDefinition(map);
        return new MapTemplate(
                id,
                definition.displayName(),
                map.text("world.template"),
                definition,
                enabled);
    }
}
