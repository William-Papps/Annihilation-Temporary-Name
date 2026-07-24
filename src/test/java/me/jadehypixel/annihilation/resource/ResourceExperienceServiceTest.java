package me.jadehypixel.annihilation.resource;

import me.jadehypixel.annihilation.classes.ClassId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.bukkit.Material;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.inventory.ItemStack;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ResourceExperienceServiceTest {
    private ServerMock server;
    private PlayerMock player;
    private WorldMock world;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void awardsUnmodifiedExperience() {
        ResourceExperienceService experience = new ResourceExperienceService();

        assertEquals(11, experience.award(player, 11));
        assertEquals(11, player.getTotalExperience());
        assertEquals(0.0D, experience.fractionalExperience(player.getUniqueId()));
    }

    @Test
    void carriesFractionalExperienceWithoutLosingLongTermValue() {
        ResourceExperienceService experience = new ResourceExperienceService();
        experience.register(ClassId.of("aura"), ignored -> 1.25D);

        assertEquals(1, experience.award(player, 1));
        assertEquals(1, experience.award(player, 1));
        assertEquals(1, experience.award(player, 1));
        assertEquals(2, experience.award(player, 1));
        assertEquals(5, player.getTotalExperience());
        assertEquals(0.0D, experience.fractionalExperience(player.getUniqueId()));
    }

    @Test
    void composesRegisteredModifiersInRegistrationOrder() {
        ResourceExperienceService experience = new ResourceExperienceService();
        experience.register(ClassId.of("self"), ignored -> 2.0D);
        experience.register(ClassId.of("aura"), ignored -> 1.25D);

        assertEquals(25, experience.award(player, 10));
        assertEquals(25, player.getTotalExperience());
    }

    @Test
    void clearDropsOnlyFractionalCarry() {
        ResourceExperienceService experience = new ResourceExperienceService();
        experience.register(ClassId.of("aura"), ignored -> 1.25D);
        experience.award(player, 1);

        experience.clear();

        assertEquals(0.0D, experience.fractionalExperience(player.getUniqueId()));
        assertEquals(1, player.getTotalExperience());
    }

    @Test
    void furnaceExtractionUsesTheSameModifiedDeliveryPath() {
        ResourceExperienceService experience = new ResourceExperienceService();
        experience.register(ClassId.of("self"), ignored -> 2.0D);
        world.getBlockAt(0, 64, 0).setType(Material.FURNACE);
        FurnaceExtractEvent event = new FurnaceExtractEvent(
                player,
                world.getBlockAt(0, 64, 0),
                new ItemStack(Material.IRON_INGOT),
                3,
                4);

        experience.onFurnaceExtract(event);

        assertEquals(0, event.getExpToDrop());
        assertEquals(8, player.getTotalExperience());
    }

    @Test
    void rejectsDuplicateAndInvalidModifiers() {
        ResourceExperienceService experience = new ResourceExperienceService();
        ClassId owner = ClassId.of("test");
        experience.register(owner, ignored -> 1.0D);

        assertThrows(IllegalArgumentException.class,
                () -> experience.register(owner, ignored -> 2.0D));

        ResourceExperienceService invalid = new ResourceExperienceService();
        invalid.register(owner, ignored -> Double.NaN);
        assertThrows(IllegalStateException.class, () -> invalid.award(player, 1));
    }
}
