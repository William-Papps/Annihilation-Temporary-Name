package me.jadehypixel.annihilation.rank;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RankCommandTest {
    private ServerMock server;
    private PluginMock plugin;
    private PlayerMock viewer;
    private UUID storedId;
    private DefaultRankXpService rankXp;
    private RankCommand command;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        viewer = server.addPlayer("Viewer");
        storedId = UUID.randomUUID();
        rankXp = new DefaultRankXpService(
                new RankService(), ignored -> {
                }, ignored -> {
                }, Logger.getAnonymousLogger(), 250L);
        rankXp.restoreRankXp(storedId, 48_250L);
        RankPlayerDirectory directory = new RankPlayerDirectory() {
            @Override
            public Optional<RankPlayer> find(String query) {
                return query.equalsIgnoreCase("William")
                        ? Optional.of(new RankPlayer(
                                storedId, "William", Optional.empty()))
                        : Optional.empty();
            }

            @Override
            public Collection<String> knownNames() {
                return List.of("William");
            }
        };
        command = new RankCommand(rankXp, new RankService(), directory);
        viewer.addAttachment(plugin, RankCommand.PERMISSION, true);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void reportsStoredOfflineRankXpRatherThanKitOrMinecraftXp() {
        viewer.setLevel(30);
        viewer.setExp(0.75F);

        assertTrue(execute(viewer, "William"));

        assertEquals("", plain(viewer.nextComponentMessage()));
        assertEquals("William's Rank", plain(viewer.nextComponentMessage()));
        assertEquals("Rank: Champion II", plain(viewer.nextComponentMessage()));
        assertEquals("Rank XP: 48,250", plain(viewer.nextComponentMessage()));
        assertEquals("Next Rank: Champion III", plain(viewer.nextComponentMessage()));
        assertEquals("Progress: 5,750 / 17,500", plain(viewer.nextComponentMessage()));
        assertTrue(plain(viewer.nextComponentMessage()).endsWith("33%"));
        assertEquals(30, viewer.getLevel());
        assertEquals(0.75F, viewer.getExp());
    }

    @Test
    void maximumRankUsesAClearTerminalMessage() {
        rankXp.restoreRankXp(storedId, 2_000_000L);

        assertTrue(execute(viewer, "William"));
        viewer.nextComponentMessage();
        viewer.nextComponentMessage();
        viewer.nextComponentMessage();
        viewer.nextComponentMessage();

        assertEquals("Maximum Rank: Annihilator",
                plain(viewer.nextComponentMessage()));
    }

    private boolean execute(CommandSender sender, String... arguments) {
        return command.onCommand(sender, new TestCommand("rank"), "rank", arguments);
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static final class TestCommand extends Command {
        private TestCommand(String name) {
            super(name);
        }

        @Override
        public boolean execute(CommandSender sender, String label, String[] arguments) {
            return false;
        }
    }
}
