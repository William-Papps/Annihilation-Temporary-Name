package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.presentation.ServerPresentationSettings;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class LobbyScoreboardRendererTest {
    @Test
    void showsRegistrySummaryAndOnlyTheConfiguredPublicAddress() {
        List<Component> lines = new LobbyScoreboardRenderer().lines(
                new ServerPresentationSettings(
                        "ANNI HEAVEN", "play.anni.example"),
                new LobbyScoreboardView(
                        "Phase 3 - Siege 1v1", 7, 2, 19));

        assertEquals(
                "play.anni.example", plain(lines.get(8)));
        assertEquals(
                "Hosted Games: 2", plain(lines.get(4)));
        assertEquals("Online: 19", plain(lines.get(6)));
        assertFalse(lines.stream().map(LobbyScoreboardRendererTest::plain)
                .anyMatch(line -> line.contains("127.0.0.1")));
    }

    private static String plain(net.kyori.adventure.text.Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
