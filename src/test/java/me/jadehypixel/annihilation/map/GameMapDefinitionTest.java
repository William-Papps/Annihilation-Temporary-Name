package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameMapDefinitionTest {
    @Test
    void coastalContainsOnlyVerifiedTeamsAndCoordinates() {
        GameMapDefinition coastal = CoastalMapDefinition.create("annihilation_coastal");

        assertEquals("coastal", coastal.id());
        assertEquals("Coastal", coastal.displayName());
        assertEquals(115, coastal.maximumBuildY());
        assertEquals(new MapPoint(-1724.5D, 20.0D, 273.5D),
                coastal.requireTeam(TeamId.RED).spawn());
        assertEquals(new MapBlockPosition(-1408, 6, 591),
                coastal.requireTeam(TeamId.BLUE).nexus());
        assertEquals(Set.of(TeamId.YELLOW, TeamId.GREEN), coastal.missingRequiredTeams());
        assertFalse(coastal.supportsFourTeamMatch());
        assertThrows(IllegalStateException.class, () -> coastal.requireTeam(TeamId.YELLOW));
    }

    @Test
    void coastalBoundsAndProtectionUseConfiguredRegions() {
        GameMapDefinition coastal = CoastalMapDefinition.create("annihilation_coastal");

        assertTrue(coastal.containsPlayable(-1739, -64, 259));
        assertTrue(coastal.containsPlayable(-1400, 320, 598));
        assertFalse(coastal.containsPlayable(-1740, 20, 259));
        assertTrue(coastal.isProtected(-1733, 6, 266));
        assertTrue(coastal.isProtected(-1408, 6, 591));
        assertFalse(coastal.isProtected(-1568, 20, 428));
    }

    @Test
    void nexusPointsOfInterestAreGeneratedForConfiguredTeams() {
        GameMapDefinition coastal = CoastalMapDefinition.create("annihilation_coastal");

        List<MapPointOfInterest> nexuses = coastal.pointsOfInterest(
                MapPointOfInterestType.NEXUS);

        assertEquals(2, nexuses.size());
        assertTrue(nexuses.stream().anyMatch(point -> point.id().equals("red_nexus")
                && point.owner().equals(Optional.of(TeamId.RED))));
        assertTrue(nexuses.stream().anyMatch(point -> point.id().equals("blue_nexus")
                && point.owner().equals(Optional.of(TeamId.BLUE))));
    }

    @Test
    void duplicateTeamsAndPointIdsAreRejected() {
        TeamMapDefinition red = team(TeamId.RED);
        assertThrows(IllegalArgumentException.class, () -> definition(
                List.of(red, red), List.of()));

        MapPointOfInterest point = MapPointOfInterest.neutral(
                "mine", MapPointOfInterestType.IRON_MINE, new MapPoint(0, 10, 0));
        assertThrows(IllegalArgumentException.class, () -> definition(
                List.of(red), List.of(point, point)));
    }

    @Test
    void pointOwnershipRequiresConfiguredTeam() {
        MapPointOfInterest yellowShop = MapPointOfInterest.owned(
                "yellow_weapon_shop",
                MapPointOfInterestType.WEAPON_SHOP,
                new MapPoint(1, 2, 3),
                TeamId.YELLOW);

        assertThrows(IllegalArgumentException.class, () -> definition(
                List.of(team(TeamId.RED)), List.of(yellowShop)));
    }

    private static GameMapDefinition definition(
            List<TeamMapDefinition> teams,
            List<MapPointOfInterest> points
    ) {
        return new GameMapDefinition(
                "test",
                "Test",
                "test_world",
                new MapPoint(0, 10, 0),
                List.of(MapRegion.verticalColumn(-10, 10, -10, 10)),
                115,
                teams,
                points);
    }

    private static TeamMapDefinition team(TeamId team) {
        return new TeamMapDefinition(
                team,
                new MapPoint(0, 10, 0),
                new MapBlockPosition(0, 5, 0),
                List.of(MapRegion.verticalColumn(-2, 2, -2, 2)));
    }
}
