package me.jadehypixel.annihilation.scoreboard;

import me.jadehypixel.annihilation.presentation.ServerPresentationSettings;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Pure Shotbow-inspired sidebar formatting with a strict 15-line boundary. */
public final class ShotbowSidebarRenderer {
    public static final int MAXIMUM_LINES = 15;
    private final Clock clock;

    public ShotbowSidebarRenderer(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Component title() {
        return Component.text("ANNI", NamedTextColor.RED)
                .decorate(TextDecoration.BOLD)
                .append(Component.text("HILATION", NamedTextColor.BLUE)
                        .decorate(TextDecoration.BOLD));
    }

    public List<Component> render(
            SidebarView view,
            ScoreboardSettings settings,
            ServerPresentationSettings presentation
    ) {
        Objects.requireNonNull(view, "view");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(presentation, "presentation");
        List<Component> lines = view.context() == ScoreboardContext.MAIN_LOBBY
                ? mainLobby(view, settings)
                : game(view, settings);
        if (lines.size() > MAXIMUM_LINES - 2) {
            lines = new ArrayList<>(
                    lines.subList(0, MAXIMUM_LINES - 2));
        }
        lines.add(Component.empty());
        lines.add(Component.text(
                presentation.displayAddress(), NamedTextColor.GOLD));
        return List.copyOf(lines);
    }

    private List<Component> mainLobby(
            SidebarView view,
            ScoreboardSettings settings
    ) {
        List<Component> lines = new ArrayList<>();
        if (settings.showCurrentGames()) {
            lines.add(Component.text("Current Games:", NamedTextColor.AQUA));
            int maximum = Math.min(
                    settings.maximumGameLines(), MAXIMUM_LINES - 4);
            view.currentGames().stream().limit(maximum).forEach(game ->
                    lines.add(Component.text("➜ ", NamedTextColor.GRAY)
                            .append(Component.text(
                                    game.mapName(), NamedTextColor.GOLD))
                            .append(Component.text(" " + game.stateText(),
                                    NamedTextColor.GREEN))));
            if (settings.showVoting() && view.voting()
                    && lines.size() - 1 < maximum) {
                lines.add(Component.text("➜ ", NamedTextColor.GRAY)
                        .append(Component.text(
                                "Voting...", NamedTextColor.YELLOW)));
            }
            if (lines.size() == 1) {
                lines.add(Component.text(
                        "No games available", NamedTextColor.DARK_GRAY));
            }
        }
        if (settings.showHostedCount() && view.hostedGameCount() > 0
                && lines.size() < MAXIMUM_LINES - 3) {
            lines.add(Component.text(
                    "Hosted Games: " + view.hostedGameCount(),
                    NamedTextColor.LIGHT_PURPLE));
        }
        return lines;
    }

    private List<Component> game(
            SidebarView view,
            ScoreboardSettings settings
    ) {
        List<Component> lines = new ArrayList<>();
        if (view.hosted()) {
            lines.add(Component.text("Hosted Game", NamedTextColor.GOLD));
        }
        if (settings.showMap()) {
            lines.add(Component.text("Map: ", NamedTextColor.GOLD)
                    .append(Component.text(
                            view.voting() ? "Voting..." : view.mapName(),
                            NamedTextColor.YELLOW)));
        }
        if (settings.showPhase() && view.phase() > 0) {
            lines.add(Component.text("Phase: ", NamedTextColor.GOLD)
                    .append(Component.text(
                            view.phase(), NamedTextColor.GREEN)));
        }
        if (settings.showNexusHealth()) {
            lines.add(Component.empty());
            view.nexuses().stream()
                    .sorted(Comparator.comparingInt(
                            nexus -> nexus.team().ordinal()))
                    .limit(8)
                    .forEach(nexus -> lines.add(nexusLine(nexus)));
        }
        if (view.phase() >= settings.showBossFromPhase()
                && view.boss().state()
                != BossScoreboardView.State.HIDDEN) {
            lines.add(Component.empty());
            lines.add(bossLine(view.boss(), settings));
        }
        return lines;
    }

    private Component nexusLine(SidebarView.NexusSummary nexus) {
        NamedTextColor color = teamColor(nexus.team());
        Component prefix = Component.text(
                teamName(nexus.team()) + " Nexus: ", color);
        return nexus.destroyed()
                ? prefix.append(Component.text(
                "DESTROYED", NamedTextColor.DARK_RED))
                : prefix.append(Component.text(
                Math.max(0, nexus.currentHealth()), color));
    }

    private Component bossLine(
            BossScoreboardView boss,
            ScoreboardSettings settings
    ) {
        return switch (boss.state()) {
            case ACTIVE -> settings.showLiveBossName()
                    ? Component.text("Boss: ", NamedTextColor.LIGHT_PURPLE)
                    .append(Component.text(
                            boss.displayName(), NamedTextColor.WHITE))
                    : Component.text(
                    "Boss: Active", NamedTextColor.LIGHT_PURPLE);
            case COOLDOWN -> settings.showNextSpawnTimer()
                    ? Component.text(
                    "Next Boss: ", NamedTextColor.LIGHT_PURPLE)
                    .append(Component.text(
                            formatRemaining(boss.nextSpawnAtEpochMillis()),
                            NamedTextColor.YELLOW))
                    : Component.text(
                    "Boss: Preparing...", NamedTextColor.YELLOW);
            case SPAWNING -> Component.text(
                    "Boss: Spawning...", NamedTextColor.YELLOW);
            case NOT_CONFIGURED -> Component.text(
                    "Boss: Not Configured", NamedTextColor.RED);
            case UNAVAILABLE -> Component.text(
                    "Boss: Unavailable", NamedTextColor.RED);
            case PREPARING, HIDDEN -> Component.text(
                    "Boss: Preparing...", NamedTextColor.YELLOW);
        };
    }

    String formatRemaining(long endsAtEpochMillis) {
        long milliseconds = Math.max(
                0L, endsAtEpochMillis - clock.millis());
        long seconds = (milliseconds + 999L) / 1000L;
        return String.format(
                java.util.Locale.ROOT,
                "%02d:%02d",
                seconds / 60L,
                seconds % 60L);
    }

    private static String teamName(TeamId team) {
        String lower = team.name().toLowerCase(java.util.Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private static NamedTextColor teamColor(TeamId team) {
        return switch (team) {
            case RED -> NamedTextColor.RED;
            case BLUE -> NamedTextColor.BLUE;
            case GREEN -> NamedTextColor.GREEN;
            case YELLOW -> NamedTextColor.YELLOW;
        };
    }
}
