package me.jadehypixel.annihilation.game;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.cooldown.CooldownService;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerMatchCleanupServiceTest {
    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void classTransitionPreservesBrewedEffectsAndAuthoritativeCooldowns() {
        var server = MockBukkit.mock();
        var plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        var player = server.addPlayer();
        CooldownService cooldowns = new CooldownService();
        CooldownKey key = new CooldownKey(
                ClassId.of("scout"),
                "grapple",
                CooldownScope.PLAYER,
                player.getUniqueId().toString());
        cooldowns.start(key, Duration.ofSeconds(5));
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.SPEED, 200, 0));
        PlayerMatchCleanupService cleanup =
                new PlayerMatchCleanupService(plugin);

        cleanup.clear(player, false);

        assertTrue(player.hasPotionEffect(PotionEffectType.SPEED));
        assertFalse(cooldowns.isReady(key));
        assertFalse(player.getAllowFlight());
    }

    @Test
    void hardMatchBoundaryClearsEveryPotionEffect() {
        var server = MockBukkit.mock();
        var plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        var player = server.addPlayer();
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.SPEED, 200, 0));
        PlayerMatchCleanupService cleanup =
                new PlayerMatchCleanupService(plugin);

        cleanup.clear(player);

        assertFalse(player.hasPotionEffect(PotionEffectType.SPEED));
    }
}
