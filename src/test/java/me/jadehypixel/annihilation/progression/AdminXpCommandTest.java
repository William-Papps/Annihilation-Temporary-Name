package me.jadehypixel.annihilation.progression;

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

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminXpCommandTest {
    private ServerMock server;
    private PluginMock plugin;
    private PlayerMock admin;
    private PlayerMock target;
    private final Map<UUID, Integer> balances = new HashMap<>();
    private AdminXpCommand command;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        admin = server.addPlayer("Admin");
        target = server.addPlayer("Target");
        command = new AdminXpCommand(
                query -> query.equalsIgnoreCase(target.getName())
                        ? Optional.of(AdminXpCommand.Recipient.online(target))
                        : Optional.empty(),
                (playerId, amount) -> {
                    int updated = Math.addExact(balances.getOrDefault(playerId, 0), amount);
                    balances.put(playerId, updated);
                    return updated;
                });
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void permissionHolderCanGrantPersistentPurchaseXp() {
        admin.addAttachment(plugin, AdminXpCommand.PERMISSION, true);

        assertTrue(execute(admin, "Target", "15000"));

        assertEquals(15_000, balances.get(target.getUniqueId()));
        assertEquals("+15000 XP (Admin grant). Balance: 15000",
                plain(target.nextComponentMessage()));
        assertEquals("Granted 15000 XP to Target. Balance: 15000",
                plain(admin.nextComponentMessage()));
    }

    @Test
    void ordinaryPlayerCannotGrantXp() {
        assertTrue(execute(admin, "Target", "15000"));

        assertTrue(balances.isEmpty());
        assertEquals("You do not have permission to use this command.",
                plain(admin.nextComponentMessage()));
        assertNull(target.nextComponentMessage());
    }

    @Test
    void invalidAndOverflowingAmountsDoNotChangeTheBalance() {
        admin.addAttachment(plugin, AdminXpCommand.PERMISSION, true);

        assertTrue(execute(admin, "Target", "0"));
        assertTrue(balances.isEmpty());
        assertEquals("XP amount must be a positive whole number.",
                plain(admin.nextComponentMessage()));

        balances.put(target.getUniqueId(), Integer.MAX_VALUE - 5);
        assertTrue(execute(admin, "Target", "10"));
        assertEquals(Integer.MAX_VALUE - 5, balances.get(target.getUniqueId()));
        assertEquals("That grant would exceed the maximum XP balance.",
                plain(admin.nextComponentMessage()));
    }

    private boolean execute(CommandSender sender, String... arguments) {
        return command.onCommand(sender, new TestCommand(), "givexp", arguments);
    }

    private static String plain(Component component) {
        return component == null
                ? null
                : PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static final class TestCommand extends Command {
        private TestCommand() {
            super("givexp");
        }

        @Override
        public boolean execute(CommandSender sender, String label, String[] arguments) {
            return false;
        }
    }
}
