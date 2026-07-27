package me.jadehypixel.annihilation.map.workshop;

import java.nio.file.Path;
import java.util.Objects;

/** One persistent editable world and its draft map definition. */
public record MapWorkshopDraft(
        String id,
        String displayName,
        String worldName,
        Path definitionFile,
        String relativeDefinitionFile
) {
    public MapWorkshopDraft {
        id = requireText(id, "id");
        displayName = requireText(displayName, "displayName");
        worldName = requireText(worldName, "worldName");
        definitionFile = Objects.requireNonNull(definitionFile, "definitionFile")
                .toAbsolutePath()
                .normalize();
        relativeDefinitionFile = requireText(
                relativeDefinitionFile, "relativeDefinitionFile");
    }

    private static String requireText(String value, String name) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException(name + " cannot be blank");
        }
        return checked;
    }
}
