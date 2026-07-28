package me.jadehypixel.annihilation.progression;

import me.jadehypixel.annihilation.rank.DefaultRankXpService;
import me.jadehypixel.annihilation.rank.RankService;
import me.jadehypixel.annihilation.rank.RankXpAwardReason;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KitXpIsolationTest {
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        player = MockBukkit.mock().addPlayer("Player");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void rankAwardDoesNotChangeKitXpOrMinecraftExperience() {
        Map<UUID, Integer> kitXp = new HashMap<>();
        kitXp.put(player.getUniqueId(), 15_000);
        Set<String> ownedKits = Set.of("civilian", "scout");
        player.setLevel(30);
        player.setExp(0.75F);
        DefaultRankXpService rankXp = new DefaultRankXpService(
                new RankService(), ignored -> {
                }, ignored -> {
                }, Logger.getAnonymousLogger(), 250L);
        KitXpCommand command = new KitXpCommand(
                playerId -> kitXp.getOrDefault(playerId, 0));

        rankXp.addRankXp(
                player.getUniqueId(), 85_000L, RankXpAwardReason.PLAYER_KILL);
        assertTrue(command.onCommand(
                player, new TestCommand(), "xp", new String[0]));

        assertEquals(15_000, kitXp.get(player.getUniqueId()));
        assertEquals(Set.of("civilian", "scout"), ownedKits);
        assertEquals("XP: 15000", PlainTextComponentSerializer.plainText()
                .serialize(player.nextComponentMessage()));
        assertEquals(30, player.getLevel());
        assertEquals(0.75F, player.getExp());
        assertEquals(85_000L, rankXp.getRankXp(player.getUniqueId()));
    }

    private static final class TestCommand extends Command {
        private TestCommand() {
            super("xp");
        }

        @Override
        public boolean execute(CommandSender sender, String label, String[] arguments) {
            return false;
        }
    }
}
