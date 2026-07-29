package me.jadehypixel.annihilation.scoreboard;

import me.jadehypixel.annihilation.presentation.ServerPresentationSettings;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShotbowSidebarRendererTest {
    private static final Instant NOW = Instant.parse("2026-07-30T00:00:00Z");
    private static final ServerPresentationSettings PRESENTATION =
            new ServerPresentationSettings(
                    "ANNI HEAVEN", "play.anniheaven.net");
    private static final ScoreboardSettings SETTINGS =
            new ScoreboardSettings(
                    true, true, 8, true, false,
                    true, true, true, 4, true, true, "MM:SS");
    private final ShotbowSidebarRenderer renderer =
            new ShotbowSidebarRenderer(Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void usesTheExactTwoColourTitle() {
        assertEquals(
                Component.text("ANNI", NamedTextColor.RED)
                        .decorate(TextDecoration.BOLD)
                        .append(Component.text(
                                "HILATION", NamedTextColor.BLUE)
                                .decorate(TextDecoration.BOLD)),
                renderer.title());
    }

    @Test
    void mainLobbyShowsCurrentGameVotingAndOnlyPublicAddress() {
        SidebarView view = new SidebarView(
                ScoreboardContext.MAIN_LOBBY,
                null,
                false,
                "",
                0,
                true,
                List.of(new SidebarView.GameSummary(
                        "Coastal", "Phase 2", UUID.randomUUID())),
                4,
                List.of(),
                BossScoreboardView.hidden());

        List<String> lines = plain(renderer.render(
                view, SETTINGS, PRESENTATION));

        assertEquals(List.of(
                "Current Games:",
                "➜ Coastal Phase 2",
                "➜ Voting...",
                "",
                "play.anniheaven.net"), lines);
        assertFalse(lines.stream().anyMatch(line ->
                line.contains("127.0.0.1")
                        || line.contains("localhost")));
    }

    @Test
    void emptyLobbyHasAnExplicitNoGamesState() {
        SidebarView view = new SidebarView(
                ScoreboardContext.MAIN_LOBBY,
                null,
                false,
                "",
                0,
                false,
                List.of(),
                0,
                List.of(),
                BossScoreboardView.hidden());

        assertEquals(List.of(
                        "Current Games:",
                        "No games available",
                        "",
                        "play.anniheaven.net"),
                plain(renderer.render(view, SETTINGS, PRESENTATION)));
    }

    @Test
    void votingUsesOnlyConfiguredTeamsAndStartingHealth() {
        SidebarView view = gameView(
                ScoreboardContext.VOTING_LOBBY,
                false,
                0,
                true,
                List.of(
                        new SidebarView.NexusSummary(TeamId.RED, 150, 150),
                        new SidebarView.NexusSummary(TeamId.BLUE, 150, 150)),
                BossScoreboardView.hidden());

        assertEquals(List.of(
                        "Map: Voting...",
                        "",
                        "Red Nexus: 150",
                        "Blue Nexus: 150",
                        "",
                        "play.anniheaven.net"),
                plain(renderer.render(view, SETTINGS, PRESENTATION)));
    }

    @Test
    void activeGameClampsDestroyedDisplayAndHidesBossBeforePhaseFour() {
        SidebarView view = gameView(
                ScoreboardContext.ACTIVE_GAME,
                false,
                2,
                false,
                List.of(
                        new SidebarView.NexusSummary(TeamId.RED, 75, 0),
                        new SidebarView.NexusSummary(TeamId.BLUE, 75, 63),
                        new SidebarView.NexusSummary(TeamId.GREEN, 75, 41),
                        new SidebarView.NexusSummary(TeamId.YELLOW, 75, 75)),
                BossScoreboardView.active("Firwen"));

        List<String> lines = plain(renderer.render(
                view, SETTINGS, PRESENTATION));
        assertEquals("Map: Coastal", lines.get(0));
        assertEquals("Phase: 2", lines.get(1));
        assertTrue(lines.contains("Red Nexus: DESTROYED"));
        assertFalse(lines.stream().anyMatch(line ->
                line.startsWith("Boss:")));
        assertTrue(lines.size() <= 15);
    }

    @Test
    void phaseFourUsesAuthoritativeAbsoluteBossCooldown() {
        SidebarView view = gameView(
                ScoreboardContext.ACTIVE_GAME,
                false,
                4,
                false,
                List.of(
                        new SidebarView.NexusSummary(TeamId.RED, 75, 58),
                        new SidebarView.NexusSummary(TeamId.BLUE, 75, 72)),
                BossScoreboardView.cooldown(
                        NOW.plusSeconds(222).toEpochMilli()));

        List<String> lines = plain(renderer.render(
                view, SETTINGS, PRESENTATION));
        assertTrue(lines.contains("Next Boss: 03:42"));
        assertFalse(lines.stream().anyMatch(line ->
                line.contains("-") || line.matches(".*\\d+\\.\\d+s.*")));
    }

    @Test
    void hostedViewUsesItsOwnValuesAndPublicSafeBossFailure() {
        SidebarView view = gameView(
                ScoreboardContext.ACTIVE_GAME,
                true,
                4,
                false,
                List.of(
                        new SidebarView.NexusSummary(TeamId.RED, 100, 100),
                        new SidebarView.NexusSummary(TeamId.BLUE, 100, 87)),
                BossScoreboardView.unavailable(false));

        List<String> lines = plain(renderer.render(
                view, SETTINGS, PRESENTATION));
        assertEquals("Hosted Game", lines.get(0));
        assertTrue(lines.contains("Blue Nexus: 87"));
        assertTrue(lines.contains("Boss: Unavailable"));
        assertFalse(lines.contains("Boss: Firwen"));
    }

    private static SidebarView gameView(
            ScoreboardContext context,
            boolean hosted,
            int phase,
            boolean voting,
            List<SidebarView.NexusSummary> nexuses,
            BossScoreboardView boss
    ) {
        return new SidebarView(
                context,
                UUID.randomUUID(),
                hosted,
                "Coastal",
                phase,
                voting,
                List.of(),
                0,
                nexuses,
                boss);
    }

    private static List<String> plain(List<Component> lines) {
        return lines.stream()
                .map(component -> PlainTextComponentSerializer.plainText()
                        .serialize(component))
                .toList();
    }
}
