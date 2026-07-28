package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.presentation.ServerPresentationSettings;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

import java.util.List;
import java.util.Objects;

/** Renders the compact registry summary used only in the main lobby. */
public final class LobbyScoreboardRenderer {
    static final String OBJECTIVE_ID = "annihilation_lobby";
    private static final List<String> ROW_KEYS = List.of(
            "lb_a", "lb_b", "lb_c", "lb_d", "lb_e",
            "lb_f", "lb_g", "lb_h", "lb_i", "lb_j");

    public void render(
            Scoreboard scoreboard,
            ServerPresentationSettings settings,
            LobbyScoreboardView view
    ) {
        Scoreboard checkedScoreboard = Objects.requireNonNull(
                scoreboard, "scoreboard");
        ServerPresentationSettings checkedSettings = Objects.requireNonNull(
                settings, "settings");
        LobbyScoreboardView checkedView = Objects.requireNonNull(view, "view");
        Objective objective = checkedScoreboard.registerNewObjective(
                OBJECTIVE_ID,
                Criteria.DUMMY,
                Component.text(
                                checkedSettings.displayName(),
                                NamedTextColor.GOLD)
                        .decorate(TextDecoration.BOLD));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        for (int index = 0; index < ROW_KEYS.size(); index++) {
            objective.getScore(ROW_KEYS.get(index))
                    .setScore(ROW_KEYS.size() - 1 - index);
        }

        List<Component> lines = lines(checkedSettings, checkedView);
        for (int index = 0; index < lines.size(); index++) {
            line(objective, index, lines.get(index));
        }
    }

    List<Component> lines(
            ServerPresentationSettings settings,
            LobbyScoreboardView view
    ) {
        return List.of(
                Component.text("Public Games", NamedTextColor.YELLOW),
                Component.text(
                        view.publicGameStatus(), NamedTextColor.WHITE),
                Component.text(
                        "Voting: " + view.votingPlayers() + " players",
                        NamedTextColor.GREEN),
                Component.empty(),
                Component.text(
                        "Hosted Games: " + view.joinableHostedGames(),
                        NamedTextColor.LIGHT_PURPLE),
                Component.text(" "),
                Component.text(
                        "Online: " + view.onlinePlayers(),
                        NamedTextColor.AQUA),
                Component.text("  "),
                Component.text(
                        settings.displayAddress(), NamedTextColor.GOLD),
                Component.text("   "));
    }

    private static void line(
            Objective objective,
            int index,
            Component component
    ) {
        objective.getScore(ROW_KEYS.get(index)).customName(component);
    }
}
