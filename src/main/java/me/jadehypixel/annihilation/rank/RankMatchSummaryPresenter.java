package me.jadehypixel.annihilation.rank;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.text.NumberFormat;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Concise end-of-match breakdown containing only categories that awarded Rank XP. */
public final class RankMatchSummaryPresenter {
    private static final NumberFormat NUMBERS = NumberFormat.getIntegerInstance(Locale.US);
    private static final Map<RankXpAwardReason, String> LABELS = labels();

    public void send(RankMatchSummary summary) {
        Objects.requireNonNull(summary, "summary");
        Player player = Bukkit.getPlayer(summary.playerId());
        if (player == null) {
            return;
        }
        player.sendMessage(Component.text(
                "Rank XP earned: +" + NUMBERS.format(summary.totalEarned()),
                NamedTextColor.GOLD));
        summary.breakdown().forEach((reason, amount) -> {
            String label = LABELS.get(reason);
            if (label != null && amount > 0L) {
                player.sendMessage(Component.text(
                        label + ": +" + NUMBERS.format(amount), NamedTextColor.GRAY));
            }
        });
        player.sendMessage(Component.text("Progress: ", NamedTextColor.GRAY)
                .append(Component.text(
                        summary.startingRank().displayName() + " → "
                                + summary.endingRank().displayName(),
                        NamedTextColor.AQUA)));
    }

    private static Map<RankXpAwardReason, String> labels() {
        EnumMap<RankXpAwardReason, String> labels =
                new EnumMap<>(RankXpAwardReason.class);
        labels.put(RankXpAwardReason.PLAYER_KILL, "Kills");
        labels.put(RankXpAwardReason.ASSIST, "Assists");
        labels.put(RankXpAwardReason.DEFENSIVE_KILL, "Defence");
        labels.put(RankXpAwardReason.NEXUS_DAMAGE, "Nexus");
        labels.put(RankXpAwardReason.NEXUS_DESTROYED_TEAM, "Nexus destroyed");
        labels.put(RankXpAwardReason.NEXUS_FINAL_HIT, "Nexus final hit");
        labels.put(RankXpAwardReason.ACTIVE_PLAY, "Active play");
        labels.put(RankXpAwardReason.MATCH_COMPLETION, "Completion");
        labels.put(RankXpAwardReason.MATCH_WIN, "Victory");
        labels.put(RankXpAwardReason.MATCH_LOSS, "Defeat");
        return Map.copyOf(labels);
    }
}
