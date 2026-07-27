package me.jadehypixel.annihilation.shop;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopWandCommandTest {
    private PlayerMock player;
    private ShopPersistence persistence;
    private ShopWandCommand command;

    @BeforeEach
    void setUp() {
        player = MockBukkit.mock().addPlayer();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        persistence = new ShopPersistence(plugin);
        command = new ShopWandCommand(persistence);
        player.setOp(true);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void givesPdcWandsForCanonicalAndAliasArguments() {
        assertTrue(execute("weapons"));
        assertEquals(ShopType.WEAPONS,
                persistence.wandType(firstWand()).orElseThrow());

        player.getInventory().clear();
        assertTrue(execute("brewery"));
        assertEquals(ShopType.BREWING,
                persistence.wandType(firstWand()).orElseThrow());
    }

    @Test
    void invalidArgumentDoesNotGiveAnItem() {
        assertTrue(execute("armor"));
        assertTrue(player.getInventory().isEmpty());
    }

    @Test
    void nonAdministratorCannotReceiveAWand() {
        player.setOp(false);

        assertTrue(execute("brewing"));
        assertTrue(player.getInventory().isEmpty());
    }

    private boolean execute(String... arguments) {
        return command.onCommand(
                player, new TestCommand(), "shopwand", arguments);
    }

    private ItemStack firstWand() {
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (persistence.wandType(item).isPresent()) {
                return item;
            }
        }
        throw new AssertionError("No shop wand in inventory");
    }

    private static final class TestCommand extends Command {
        private TestCommand() {
            super("shopwand");
        }

        @Override
        public boolean execute(CommandSender sender, String label, String[] arguments) {
            return false;
        }
    }
}
