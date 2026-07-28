package me.jadehypixel.annihilation.admin;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminModeServiceTest {
    private ServerMock server;
    private PluginMock plugin;
    private PlayerMock player;
    private AdminModeService service;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        server.getPluginManager().addPermission(new Permission(
                AdminModeService.PERMISSION,
                PermissionDefault.OP));
        server.getPluginManager().addPermission(new Permission(
                "worldedit.selection.pos",
                PermissionDefault.OP));
        player = server.addPlayer();
        player.setOp(true);
        service = new AdminModeService(plugin);
    }

    @AfterEach
    void tearDown() {
        service.close();
        MockBukkit.unmock();
    }

    @Test
    void suppressesWorldEditUntilAdminModeIsEnabled() {
        assertFalse(player.hasPermission("worldedit.selection.pos"));

        service.onCommand(
                player,
                new TestCommand("adminmode"),
                "adminmode",
                new String[]{"on"});

        assertTrue(service.enabled(player));
        assertTrue(player.hasPermission("worldedit.selection.pos"));
    }

    @Test
    void blocksAdminAndWorldEditCommandsUntilEnabled() {
        PlayerCommandPreprocessEvent adminCommand =
                new PlayerCommandPreprocessEvent(player, "/annimap status");
        service.onCommandPreprocess(adminCommand);
        assertTrue(adminCommand.isCancelled());

        PlayerCommandPreprocessEvent worldEditCommand =
                new PlayerCommandPreprocessEvent(player, "//set stone");
        service.onCommandPreprocess(worldEditCommand);
        assertTrue(worldEditCommand.isCancelled());

        service.onCommand(
                player,
                new TestCommand("adminmode"),
                "adminmode",
                new String[]{"on"});

        PlayerCommandPreprocessEvent allowed =
                new PlayerCommandPreprocessEvent(player, "/annimap status");
        service.onCommandPreprocess(allowed);
        assertFalse(allowed.isCancelled());
    }

    @Test
    void ordinaryPlayerCommandsRemainAvailableWhileDisabled() {
        PlayerCommandPreprocessEvent ordinary =
                new PlayerCommandPreprocessEvent(player, "/join red");

        service.onCommandPreprocess(ordinary);

        assertFalse(ordinary.isCancelled());
    }

    private static final class TestCommand extends Command {
        private TestCommand(String name) {
            super(name);
        }

        @Override
        public boolean execute(
                CommandSender sender,
                String commandLabel,
                String[] arguments
        ) {
            return false;
        }
    }
}
