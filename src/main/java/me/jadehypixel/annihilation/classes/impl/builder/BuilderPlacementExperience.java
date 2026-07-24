package me.jadehypixel.annihilation.classes.impl.builder;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

import java.util.Objects;
import java.util.UUID;

final class BuilderPlacementExperience implements Listener {
    private static final String COOLDOWN_ID = "placement_xp";

    private final ClassEnvironment environment;
    private final BuilderSettings settings;

    BuilderPlacementExperience(ClassEnvironment environment, BuilderSettings settings) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (!environment.activeClassGuard().isActive(player, OfficialClassIds.BUILDER)) {
            return;
        }
        CooldownKey key = cooldown(player.getUniqueId());
        if (!environment.cooldowns().isReady(key)) {
            return;
        }
        player.giveExp(settings.placementExperience());
        environment.cooldowns().start(key, settings.placementExperienceCooldown());
    }

    private static CooldownKey cooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.BUILDER,
                COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }
}
