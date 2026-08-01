package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.Objects;
import java.util.Optional;

/**
 * One map-relative decision path shared by building, breaking and class
 * abilities. Runtime worlds use the immutable template coordinates unchanged.
 */
public final class MapActionRegionPolicy {
    public Decision inspect(GameMapDefinition map, int x, int y, int z) {
        GameMapDefinition checkedMap = Objects.requireNonNull(map, "map");
        boolean playable = checkedMap.containsPlayable(x, y, z);
        boolean globallyProtected = checkedMap.isGloballyProtected(x, y, z);
        Optional<TeamId> protectedTeam = checkedMap.protectedTeamAt(x, y, z);
        Optional<TeamId> nexusTeam = checkedMap.nexusAt(x, y, z);
        DenialRule denial = !playable
                ? DenialRule.OUTSIDE_PLAYABLE_MAP
                : globallyProtected
                ? DenialRule.MAP_PROTECTION
                : protectedTeam.isPresent()
                ? DenialRule.TEAM_BASE_PROTECTION
                : DenialRule.NONE;
        return new Decision(
                playable,
                globallyProtected,
                protectedTeam,
                nexusTeam,
                !playable,
                denial);
    }

    public boolean waterFlowAllowed(
            Decision source,
            Decision target
    ) {
        Decision checkedSource = Objects.requireNonNull(
                source, "source");
        Decision checkedTarget = Objects.requireNonNull(
                target, "target");
        return !checkedSource.voidRisk()
                && !checkedTarget.voidRisk()
                && !checkedTarget.globallyProtected()
                && checkedTarget.protectedTeam().isEmpty();
    }

    public enum DenialRule {
        NONE,
        OUTSIDE_PLAYABLE_MAP,
        MAP_PROTECTION,
        TEAM_BASE_PROTECTION
    }

    public record Decision(
            boolean playable,
            boolean globallyProtected,
            Optional<TeamId> protectedTeam,
            Optional<TeamId> nexusTeam,
            boolean voidRisk,
            DenialRule denialRule
    ) {
        public Decision {
            Objects.requireNonNull(protectedTeam, "protectedTeam");
            Objects.requireNonNull(nexusTeam, "nexusTeam");
            Objects.requireNonNull(denialRule, "denialRule");
        }

        public boolean placeAllowed() {
            return denialRule == DenialRule.NONE;
        }

        public boolean breakAllowed() {
            return denialRule == DenialRule.NONE;
        }

        public boolean abilityAllowed() {
            return denialRule == DenialRule.NONE;
        }

        /**
         * Normal interaction with an existing block does not alter the map.
         * It remains available inside an authored nexus/base-protection region
         * so players can use the map's chests and utility blocks there.
         */
        public boolean interactionAllowed() {
            return playable;
        }
    }
}
