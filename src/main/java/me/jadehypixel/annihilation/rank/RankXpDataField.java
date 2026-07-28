package me.jadehypixel.annihilation.rank;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Objects;

/** Backward-compatible playerdata.yml codec for the separate long rank_xp field. */
public final class RankXpDataField {
    public static final String FIELD = "rank_xp";

    private RankXpDataField() {
    }

    public static long read(ConfigurationSection data, String playerPath) {
        Objects.requireNonNull(data, "data");
        String path = checkedPath(playerPath) + "." + FIELD;
        return Math.max(0L, data.getLong(path, 0L));
    }

    public static void write(ConfigurationSection data, String playerPath, long rankXp) {
        Objects.requireNonNull(data, "data");
        if (rankXp < 0L) {
            throw new IllegalArgumentException("rankXp cannot be negative");
        }
        data.set(checkedPath(playerPath) + "." + FIELD, rankXp);
    }

    private static String checkedPath(String playerPath) {
        String checked = Objects.requireNonNull(playerPath, "playerPath").trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException("playerPath cannot be blank");
        }
        return checked;
    }
}
