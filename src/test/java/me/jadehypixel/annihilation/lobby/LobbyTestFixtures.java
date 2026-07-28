package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.map.GameMapDefinition;
import me.jadehypixel.annihilation.map.MapBlockPosition;
import me.jadehypixel.annihilation.map.MapPoint;
import me.jadehypixel.annihilation.map.MapRegion;
import me.jadehypixel.annihilation.map.MapTemplate;
import me.jadehypixel.annihilation.map.MapTemplateRegistry;
import me.jadehypixel.annihilation.map.TeamMapDefinition;
import me.jadehypixel.annihilation.team.TeamId;

import java.util.List;
import java.util.Set;
import java.util.UUID;

final class LobbyTestFixtures {
    private LobbyTestFixtures() {
    }

    static MapTemplateRegistry maps() {
        GameMapDefinition definition = new GameMapDefinition(
                "siege-1v1",
                "Siege 1v1",
                "annihilation_siege_1v1",
                new MapPoint(0.5D, 65.0D, 0.5D),
                List.of(MapRegion.verticalColumn(-20, 20, -20, 20)),
                255,
                List.of(
                        team(TeamId.RED, -10),
                        team(TeamId.BLUE, 10)),
                List.of());
        MapTemplate template = new MapTemplate(
                "siege-1v1",
                "Siege 1v1",
                "maps/siege-1v1.zip",
                definition,
                true);
        return new MapTemplateRegistry(List.of(template), template.id());
    }

    static GameInstance publicGame(GameLifecycleState lifecycle) {
        return GameInstance.builder(GameCategory.PUBLIC)
                .displayId("public-one")
                .mapTemplateId("siege-1v1")
                .worldId("public-world")
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .lifecycle(lifecycle)
                .build();
    }

    static GameInstance hostedGame(
            UUID hostId,
            GameVisibility visibility
    ) {
        return GameInstance.builder(GameCategory.HOSTED)
                .displayId("hosted-one")
                .mapTemplateId("siege-1v1")
                .worldId("hosted-world")
                .hostId(hostId)
                .visibility(visibility)
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .lifecycle(GameLifecycleState.LOBBY)
                .build();
    }

    private static TeamMapDefinition team(TeamId id, int x) {
        return new TeamMapDefinition(
                id,
                new MapPoint(x + 0.5D, 65.0D, 0.5D),
                new MapBlockPosition(x, 60, 0),
                List.of(MapRegion.verticalColumn(x - 2, x + 2, -2, 2)));
    }
}
