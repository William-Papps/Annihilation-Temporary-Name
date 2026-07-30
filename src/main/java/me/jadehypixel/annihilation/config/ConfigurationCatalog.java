package me.jadehypixel.annihilation.config;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.OfficialClassIds;

import java.util.ArrayList;
import java.util.List;

/** The authoritative list of operator configuration documents shipped by the plugin. */
public final class ConfigurationCatalog {
    private static final List<String> MENU_IDS = List.of(
            "boss-loot",
            "boss-fairy-loot",
            "class-selector",
            "preferences",
            "class-layout",
            "kit-shop",
            "cosmetics",
            "stats",
            "game-browser",
            "hosted-map-selector",
            "hosted-visibility",
            "hosted-review",
            "hosted-controls",
            "team-selector",
            "map-vote",
            "class-alchemist-tome",
            "class-bard-song",
            "class-engineer-charge",
            "class-hunter-trap",
            "class-rift-walker-destination",
            "class-wizard-spell");

    private ConfigurationCatalog() {
    }

    public static List<ConfigurationFileSpec> standardFiles() {
        List<ConfigurationFileSpec> files = new ArrayList<>();
        files.add(new ConfigurationFileSpec(
                "config.yml",
                PluginConfigurationMigrator.CURRENT_VERSION,
                ReloadCategory.RESTART));
        files.add(file("messages.yml", ReloadCategory.LIVE));
        files.add(file("theme.yml", ReloadCategory.LIVE));
        files.add(file("gameplay.yml", ReloadCategory.NEXT_MATCH));
        files.add(file("phases.yml", ReloadCategory.NEXT_MATCH));
        files.add(file("nexus.yml", ReloadCategory.NEXT_MATCH));
        files.add(file("teams.yml", ReloadCategory.NEXT_MATCH));
        files.add(file("lobby.yml", ReloadCategory.NEXT_MATCH));
        files.add(file("combat.yml", ReloadCategory.LIVE));
        files.add(file("progression.yml", ReloadCategory.LIVE));
        files.add(file("shops.yml", ReloadCategory.NEXT_APPLICATION));
        files.add(file("maps.yml", ReloadCategory.RESTART));
        files.add(file("maps/siege-1v1.yml", ReloadCategory.RESTART));
        for (ClassId classId : OfficialClassIds.ALL) {
            files.add(file("classes/" + classId.value() + ".yml", ReloadCategory.NEXT_APPLICATION));
        }
        for (String menuId : MENU_IDS) {
            files.add(file("menus/" + menuId + ".yml", ReloadCategory.NEXT_APPLICATION));
        }
        return List.copyOf(files);
    }

    private static ConfigurationFileSpec file(String path, ReloadCategory category) {
        return new ConfigurationFileSpec(path, 1, category);
    }
}
