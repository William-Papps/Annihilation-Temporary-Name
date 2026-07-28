package me.jadehypixel.annihilation.game.instance;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/** Stable modifier IDs selected for one game. Definitions arrive in Milestone 7. */
public final class GameModifierSet {
    private static final Pattern VALID_ID =
            Pattern.compile("[a-z][a-z0-9]*(?:_[a-z0-9]+)*");
    private final Set<String> enabled = new LinkedHashSet<>();

    public GameModifierSet(Set<String> enabled) {
        Objects.requireNonNull(enabled, "enabled").forEach(this::enable);
    }

    public synchronized boolean enable(String modifierId) {
        return enabled.add(normalize(modifierId));
    }

    public synchronized boolean disable(String modifierId) {
        return enabled.remove(normalize(modifierId));
    }

    public synchronized boolean contains(String modifierId) {
        return enabled.contains(normalize(modifierId));
    }

    public synchronized Set<String> enabled() {
        return Set.copyOf(enabled);
    }

    private static String normalize(String modifierId) {
        String checked = Objects.requireNonNull(modifierId, "modifierId")
                .trim()
                .toLowerCase(Locale.ROOT)
                .replace('-', '_');
        if (!VALID_ID.matcher(checked).matches()) {
            throw new IllegalArgumentException("Invalid modifier ID: " + modifierId);
        }
        return checked;
    }
}
