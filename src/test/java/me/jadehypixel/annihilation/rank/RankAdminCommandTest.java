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
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RankAdminCommandTest {
    private PluginMock plugin;
    private PlayerMock admin;
    private PlayerMock target;
    private DefaultRankXpService rankXp;
    private RankAdminCommand command;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        admin = server.addPlayer("Admin");
        target = server.addPlayer("Target");
        rankXp = new DefaultRankXpService(
                new RankService(), ignored -> {
                }, ignored -> {
                }, Logger.getAnonymousLogger(), 250L);
        RankPlayerDirectory directory = new RankPlayerDirectory() {
            @Override
            public Optional<RankPlayer> find(String query) {
                return query.equalsIgnoreCase(target.getName())
                        ? Optional.of(RankPlayer.online(target)) : Optional.empty();
            }

            @Override
            public Collection<String> knownNames() {
                return List.of(target.getName());
            }
        };
        command = new RankAdminCommand(rankXp, directory, Logger.getAnonymousLogger());
        admin.addAttachment(plugin, RankAdminCommand.PERMISSION, true);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void addSetAndGetUseOnlyTheRankXpLedger() {
        assertTrue(execute("add", "Target", "85000"));
        assertEquals(85_000L, rankXp.getRankXp(target.getUniqueId()));
        assertTrue(plain(admin.nextComponentMessage()).contains(
                "Novice I → Master I"));

        assertTrue(execute("get", "Target"));
        assertEquals("Target: 85,000 Rank XP (Master I)",
                plain(admin.nextComponentMessage()));
    }

    @Test
    void removalClampsAtZeroAndNegativeInputIsRejected() {
        rankXp.restoreRankXp(target.getUniqueId(), 20L);

        assertTrue(execute("remove", "Target", "500"));
        assertEquals(0L, rankXp.getRankXp(target.getUniqueId()));
        admin.nextComponentMessage();

        assertTrue(execute("set", "Target", "-1"));
        assertEquals(0L, rankXp.getRankXp(target.getUniqueId()));
        assertEquals("Amount must be a non-negative whole number.",
                plain(admin.nextComponentMessage()));
    }

    private boolean execute(String... arguments) {
        return command.onCommand(
                admin, new TestCommand(), "rankadmin", arguments);
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static final class TestCommand extends Command {
        private TestCommand() {
            super("rankadmin");
        }

        @Override
        public boolean execute(CommandSender sender, String label, String[] arguments) {
            return false;
        }
    }
}
