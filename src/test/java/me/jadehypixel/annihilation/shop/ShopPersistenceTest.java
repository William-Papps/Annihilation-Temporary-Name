package me.jadehypixel.annihilation.shop;

import org.bukkit.Material;
import org.bukkit.block.Sign;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopPersistenceTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private ShopPersistence persistence;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        persistence = new ShopPersistence(plugin, ignored -> {
            // MockBukkit does not implement Sign#setWaxed; production does.
        });
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void wandIdentityUsesPersistentDataRatherThanItsVisibleName() {
        ItemStack wand = persistence.createWand(ShopType.WEAPONS);
        assertEquals(ShopType.WEAPONS, persistence.wandType(wand).orElseThrow());

        wand.editMeta(meta -> meta.displayName(null));
        assertEquals(ShopType.WEAPONS, persistence.wandType(wand).orElseThrow());
    }

    @Test
    void signTypeSurvivesReadingANewBlockState() {
        world.getBlockAt(0, 64, 0).setType(Material.OAK_SIGN);
        Sign sign = (Sign) world.getBlockAt(0, 64, 0).getState();

        assertTrue(persistence.configure(sign, ShopType.BREWING));
        Sign reloaded = (Sign) world.getBlockAt(0, 64, 0).getState();

        assertEquals(ShopType.BREWING, persistence.signType(reloaded).orElseThrow());
    }
}
