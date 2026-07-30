package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameMapDefinitionTest {
    @Test
    void siegeContainsTheVerifiedOneVsOneTeamsAndCoordinates() {
        GameMapDefinition siege = siege();

        assertEquals("siege-1v1", siege.id());
        assertEquals("Siege 1v1", siege.displayName());
        assertEquals(255, siege.maximumBuildY());
        assertEquals(new MapPoint(2873.5D, 185.0625D, 3887.5D),
                siege.requireTeam(TeamId.RED).spawn());
        assertEquals(new MapBlockPosition(3033, 158, 4251),
                siege.requireTeam(TeamId.BLUE).nexus());
        assertEquals(Set.of(TeamId.YELLOW, TeamId.GREEN), siege.missingRequiredTeams());
        assertFalse(siege.supportsFourTeamMatch());
        assertThrows(IllegalStateException.class, () -> siege.requireTeam(TeamId.YELLOW));
    }

    @Test
    void siegeBoundsAndProtectionUseConfiguredRegions() {
        GameMapDefinition siege = siege();

        assertTrue(siege.containsPlayable(2816, -64, 3840));
        assertTrue(siege.containsPlayable(3087, 320, 4303));
        assertFalse(siege.containsPlayable(2815, 185, 3840));
        assertTrue(siege.isProtected(2871, 158, 3897));
        assertTrue(siege.isProtected(3033, 158, 4251));
        assertEquals(Optional.of(TeamId.RED),
                siege.protectedTeamAt(2871, 158, 3897));
        assertEquals(Optional.of(TeamId.BLUE),
                siege.protectedTeamAt(3033, 158, 4251));
        assertFalse(siege.isProtected(2952, 146, 4074));
    }

    @Test
    void mapWideProtectedRegionsProtectWithoutTeamOwnership() {
        GameMapDefinition map = new GameMapDefinition(
                "test",
                "Test",
                "test_world",
                new MapPoint(0, 10, 0),
                List.of(MapRegion.verticalColumn(-10, 10, -10, 10)),
                List.of(new MapRegion(3, 5, 60, 65, 7, 9)),
                115,
                List.of(team(TeamId.RED)),
                List.of());

        assertTrue(map.isProtected(4, 62, 8));
        assertFalse(map.isProtected(6, 62, 8));
        assertEquals(List.of(new MapRegion(3, 5, 60, 65, 7, 9)),
                map.protectedRegions());
    }

    @Test
    void nexusPointsOfInterestAreGeneratedForConfiguredTeams() {
        GameMapDefinition siege = siege();

        List<MapPointOfInterest> nexuses = siege.pointsOfInterest(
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

    @Test
    void teamRandomlySelectsFromAllConfiguredSpawnPoints() {
        List<MapPoint> spawns = List.of(
                new MapPoint(1, 64, 1),
                new MapPoint(2, 64, 2),
                new MapPoint(3, 64, 3),
                new MapPoint(4, 64, 4));
        TeamMapDefinition team = new TeamMapDefinition(
                TeamId.RED,
                spawns,
                spawns.getFirst(),
                spawns.getFirst(),
                new MapBlockPosition(0, 5, 0),
                List.of(MapRegion.verticalColumn(-5, 5, -5, 5)));

        Random random = new Random(42L);
        Set<MapPoint> selected = IntStream.range(0, 100)
                .mapToObj(ignored -> team.randomSpawn(random))
                .collect(Collectors.toSet());

        assertEquals(Set.copyOf(spawns), selected);
        assertEquals(spawns.getFirst(), team.spawn());
    }

    @Test
    void runtimeWorldRetargetingDoesNotMutateTheTemplateDefinition() {
        GameMapDefinition source = siege();

        GameMapDefinition runtime = source.inWorld(
                "anni_siege-1v1_0123456789ab");

        assertEquals("annihilation_siege_1v1", source.worldName());
        assertEquals("anni_siege-1v1_0123456789ab", runtime.worldName());
        assertEquals(source.center(), runtime.center());
        assertEquals(source.teams(), runtime.teams());
        assertEquals(source.protectedRegions(), runtime.protectedRegions());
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

    private static GameMapDefinition siege() {
        return new GameMapDefinition(
                "siege-1v1",
                "Siege 1v1",
                "annihilation_siege_1v1",
                new MapPoint(2952.5D, 146.0D, 4074.5D),
                List.of(MapRegion.verticalColumn(2816, 3087, 3840, 4303)),
                255,
                List.of(
                        new TeamMapDefinition(
                                TeamId.RED,
                                new MapPoint(2873.5D, 185.0625D, 3887.5D),
                                new MapBlockPosition(2871, 158, 3897),
                                List.of(new MapRegion(2859, 2883, 130, 220, 3885, 3909))),
                        new TeamMapDefinition(
                                TeamId.BLUE,
                                new MapPoint(3031.5D, 185.0625D, 4261.5D),
                                new MapBlockPosition(3033, 158, 4251),
                                List.of(new MapRegion(3021, 3045, 130, 220, 4239, 4263)))),
                List.of());
    }
}
