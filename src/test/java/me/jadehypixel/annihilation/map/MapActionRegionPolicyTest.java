package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapActionRegionPolicyTest {
    private final MapActionRegionPolicy policy = new MapActionRegionPolicy();

    @Test
    void redAndBlueUseTheSameProtectionDecisionPath() {
        GameMapDefinition map = map("template");

        MapActionRegionPolicy.Decision red =
                policy.inspect(map, -90, 70, 0);
        MapActionRegionPolicy.Decision blue =
                policy.inspect(map, 90, 70, 0);

        assertEquals(MapActionRegionPolicy.DenialRule.TEAM_BASE_PROTECTION,
                red.denialRule());
        assertEquals(MapActionRegionPolicy.DenialRule.TEAM_BASE_PROTECTION,
                blue.denialRule());
        assertEquals(TeamId.RED, red.protectedTeam().orElseThrow());
        assertEquals(TeamId.BLUE, blue.protectedTeam().orElseThrow());
        assertFalse(red.breakAllowed());
        assertFalse(blue.placeAllowed());
        assertFalse(red.abilityAllowed());
        assertFalse(blue.abilityAllowed());
        assertTrue(red.interactionAllowed());
        assertTrue(blue.interactionAllowed());
    }

    @Test
    void clonedRuntimeWorldKeepsIdenticalCoordinateDecisions() {
        GameMapDefinition template = map("template");
        GameMapDefinition clone = template.inWorld("anni_test_a1b2c3");

        assertEquals(
                policy.inspect(template, 0, 70, 0),
                policy.inspect(clone, 0, 70, 0));
        assertEquals(
                policy.inspect(template, -90, 70, 0),
                policy.inspect(clone, -90, 70, 0));
    }

    @Test
    void outsidePlayableMapIsAConsistentVoidRiskDenial() {
        MapActionRegionPolicy.Decision decision =
                policy.inspect(map("template"), 101, 70, 0);

        assertFalse(decision.playable());
        assertTrue(decision.voidRisk());
        assertEquals(MapActionRegionPolicy.DenialRule.OUTSIDE_PLAYABLE_MAP,
                decision.denialRule());
        assertFalse(decision.breakAllowed());
        assertFalse(decision.placeAllowed());
        assertFalse(decision.abilityAllowed());
        assertFalse(decision.interactionAllowed());
    }

    @Test
    void ordinaryPlayableGroundAllowsEveryMapAction() {
        MapActionRegionPolicy.Decision decision =
                policy.inspect(map("template"), 0, 70, 0);

        assertTrue(decision.playable());
        assertEquals(MapActionRegionPolicy.DenialRule.NONE,
                decision.denialRule());
        assertTrue(decision.breakAllowed());
        assertTrue(decision.placeAllowed());
        assertTrue(decision.abilityAllowed());
    }

    @Test
    void waterFlowsInsideOrdinaryMapButNotIntoBasesOrVoid() {
        GameMapDefinition map = map("template");
        MapActionRegionPolicy.Decision source =
                policy.inspect(map, 0, 70, 0);

        assertTrue(policy.waterFlowAllowed(
                source, policy.inspect(map, 1, 70, 0)));
        assertFalse(policy.waterFlowAllowed(
                source, policy.inspect(map, 90, 70, 0)));
        assertFalse(policy.waterFlowAllowed(
                source, policy.inspect(map, 101, 70, 0)));
        assertFalse(policy.waterFlowAllowed(
                policy.inspect(map, 101, 70, 0), source));
    }

    private static GameMapDefinition map(String world) {
        return new GameMapDefinition(
                "test",
                "Test",
                world,
                new MapPoint(0, 70, 0),
                List.of(MapRegion.verticalColumn(-100, 100, -100, 100)),
                List.of(new MapRegion(-2, 2, 60, 80, 20, 24)),
                200,
                List.of(
                        team(TeamId.RED, -90),
                        team(TeamId.BLUE, 90)),
                List.of());
    }

    private static TeamMapDefinition team(TeamId team, int x) {
        return new TeamMapDefinition(
                team,
                new MapPoint(x, 70, 0),
                new MapBlockPosition(x, 69, 0),
                List.of(new MapRegion(
                        x - 5, x + 5, 60, 80, -5, 5)));
    }
}
