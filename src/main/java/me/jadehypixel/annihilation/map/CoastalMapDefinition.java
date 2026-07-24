package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.List;

/**
 * Coordinates already verified against the bundled Coastal archive.
 * Yellow/Green and other feature anchors stay absent until verified.
 */
public final class CoastalMapDefinition {
    private CoastalMapDefinition() {
    }

    public static GameMapDefinition create(String worldName) {
        return new GameMapDefinition(
                "coastal",
                "Coastal",
                worldName,
                new MapPoint(-1568.5D, 20.0D, 428.5D),
                List.of(MapRegion.verticalColumn(-1739, -1400, 259, 598)),
                115,
                List.of(
                        new TeamMapDefinition(
                                TeamId.RED,
                                new MapPoint(-1724.5D, 20.0D, 273.5D),
                                new MapBlockPosition(-1733, 6, 266),
                                List.of(MapRegion.verticalColumn(-1739, -1715, 259, 284))),
                        new TeamMapDefinition(
                                TeamId.BLUE,
                                new MapPoint(-1413.5D, 20.0D, 584.5D),
                                new MapBlockPosition(-1408, 6, 591),
                                List.of(MapRegion.verticalColumn(-1424, -1400, 573, 598)))),
                List.of());
    }
}
