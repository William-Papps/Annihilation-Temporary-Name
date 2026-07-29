package me.jadehypixel.annihilation.combat.logout;

import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.map.GameMapDefinition;
import me.jadehypixel.annihilation.map.MapBlockPosition;
import me.jadehypixel.annihilation.map.TeamMapDefinition;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;

import java.util.Objects;
import java.util.function.Function;

/** Instance-aware enemy base/Nexus restriction resolver. */
final class EnemyNexusLogoutPolicy {
    private final Function<GameInstance, GameMapDefinition> maps;

    EnemyNexusLogoutPolicy(
            Function<GameInstance, GameMapDefinition> maps
    ) {
        this.maps = Objects.requireNonNull(maps, "maps");
    }

    boolean restricted(
            GameInstance game,
            TeamId ownTeam,
            Location location,
            CombatLogoutSettings settings
    ) {
        if (!settings.restrictedRejoinEnabled()
                || !game.worldId().equals(
                location.getWorld().getName())) {
            return false;
        }
        for (TeamMapDefinition enemy :
                maps.apply(game).teams().values()) {
            if (enemy.team() == ownTeam
                    || !game.teams().configuredTeams()
                    .contains(enemy.team())) {
                continue;
            }
            if (!enemy.protectedRegions().isEmpty()) {
                if (enemy.protectedRegions().stream()
                        .anyMatch(region -> region.contains(
                                location.getBlockX(),
                                location.getBlockY(),
                                location.getBlockZ()))) {
                    return true;
                }
                continue;
            }
            MapBlockPosition nexus = enemy.nexus();
            double dx = location.getX() - (nexus.x() + 0.5D);
            double dz = location.getZ() - (nexus.z() + 0.5D);
            if (dx * dx + dz * dz
                    <= settings.enemyNexusRadius()
                    * settings.enemyNexusRadius()) {
                return true;
            }
        }
        return false;
    }
}
