package me.jadehypixel.annihilation.stash;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemStashServiceTest {
    @TempDir
    Path directory;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        player = MockBukkit.mock().addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void persistsExactMetadataAndAbsoluteExpiry() {
        MutableClock clock = new MutableClock();
        ItemStashService service = service(clock);
        ItemStack reward = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta meta = reward.getItemMeta();
        meta.displayName(Component.text("Exact Legendary"));
        meta.setUnbreakable(true);
        reward.setItemMeta(meta);
        service.store(player.getUniqueId(), reward, Duration.ofSeconds(180),
                StashSourceType.BOSS_LEGENDARY, "firwen", "match",
                Optional.of("FIRWEN"), Optional.of(UUID.randomUUID()));
        service.close();

        clock.advance(Duration.ofSeconds(60));
        ItemStashService loaded = service(clock);
        loaded.load();

        assertEquals(1, loaded.entries(player.getUniqueId()).size());
        assertTrue(loaded.entries(player.getUniqueId()).getFirst().item().isSimilar(reward));
        clock.advance(Duration.ofSeconds(121));
        assertEquals(0, loaded.entries(player.getUniqueId()).size());
    }

    @Test
    void fullInventoryDoesNotConsumeEntry() {
        ItemStashService service = service(new MutableClock());
        StashEntry entry = service.store(
                player.getUniqueId(), new ItemStack(Material.DIAMOND_SWORD),
                StashSourceType.BOSS_LEGENDARY, "firwen", "match",
                Optional.empty(), Optional.empty());
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.COBBLESTONE, 64));
        }

        assertEquals(ItemStashService.ClaimResult.INVENTORY_FULL,
                service.claim(player.getUniqueId(), entry.id(), player.getInventory()));
        assertEquals(1, service.entries(player.getUniqueId()).size());
    }

    @Test
    void successfulClaimRemovesEntryOnce() {
        ItemStashService service = service(new MutableClock());
        StashEntry entry = service.store(
                player.getUniqueId(), new ItemStack(Material.DIAMOND),
                StashSourceType.OTHER, "test", "match",
                Optional.empty(), Optional.empty());

        assertEquals(ItemStashService.ClaimResult.CLAIMED,
                service.claim(player.getUniqueId(), entry.id(), player.getInventory()));
        assertEquals(ItemStashService.ClaimResult.MISSING_OR_EXPIRED,
                service.claim(player.getUniqueId(), entry.id(), player.getInventory()));
    }

    private ItemStashService service(Clock clock) {
        return new ItemStashService(
                directory, Duration.ofSeconds(180), Logger.getAnonymousLogger(), clock);
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
