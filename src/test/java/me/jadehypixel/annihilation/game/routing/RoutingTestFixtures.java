package me.jadehypixel.annihilation.game.routing;

import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.team.TeamId;

import java.time.Duration;
import java.util.Set;

final class RoutingTestFixtures {
    private RoutingTestFixtures() {
    }

    static GameInstance runningPublicGame() {
        return GameInstance.builder(GameCategory.PUBLIC)
                .displayId("public-routing")
                .mapTemplateId("siege-1v1")
                .worldId("routing-world")
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .lifecycle(GameLifecycleState.RUNNING)
                .build();
    }

    static PublicGameRoutingSettings settings() {
        return new PublicGameRoutingSettings(
                true,
                2,
                3,
                120,
                Duration.ofSeconds(5),
                Duration.ofSeconds(30),
                true,
                true,
                2);
    }
}
