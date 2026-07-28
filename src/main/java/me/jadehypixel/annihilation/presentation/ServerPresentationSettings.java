package me.jadehypixel.annihilation.presentation;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;

import java.util.Objects;

/**
 * Explicit public identity shown to players.
 *
 * <p>No bind address, backend hostname or tunnel address is inspected.</p>
 */
public record ServerPresentationSettings(
        String displayName,
        String displayAddress
) {
    private static final int MAXIMUM_DISPLAY_NAME_LENGTH = 32;
    private static final int MAXIMUM_DISPLAY_ADDRESS_LENGTH = 64;

    public ServerPresentationSettings {
        displayName = requireLine(
                displayName, "server.display-name", MAXIMUM_DISPLAY_NAME_LENGTH);
        displayAddress = requireLine(
                displayAddress,
                "server.display-address",
                MAXIMUM_DISPLAY_ADDRESS_LENGTH);
    }

    public static ServerPresentationSettings from(
            ConfigurationSnapshot snapshot
    ) {
        ConfigurationDocument config = Objects.requireNonNull(
                snapshot, "snapshot").require("config.yml");
        return new ServerPresentationSettings(
                config.text("server.display-name"),
                config.text("server.display-address"));
    }

    private static String requireLine(
            String value,
            String path,
            int maximumLength
    ) {
        String checked = Objects.requireNonNull(value, path).trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException(path + " cannot be blank");
        }
        if (checked.length() > maximumLength) {
            throw new IllegalArgumentException(
                    path + " cannot exceed " + maximumLength + " characters");
        }
        if (checked.chars().anyMatch(character ->
                Character.isISOControl(character))) {
            throw new IllegalArgumentException(
                    path + " must be one visible line");
        }
        return checked;
    }
}
