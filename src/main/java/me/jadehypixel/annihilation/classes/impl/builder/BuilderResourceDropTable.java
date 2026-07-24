package me.jadehypixel.annihilation.classes.impl.builder;

import me.jadehypixel.annihilation.classes.random.ChanceRoller;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

final class BuilderResourceDropTable {
    private BuilderResourceDropTable() {
    }

    static ResourceDrop roll(
            ChanceRoller random,
            BuilderSettings settings,
            TeamId team
    ) {
        ChanceRoller checkedRandom = Objects.requireNonNull(random, "random");
        BuilderSettings checkedSettings = Objects.requireNonNull(settings, "settings");
        List<ResourceStack> resources = new ArrayList<>();
        for (BuilderResource resource : BuilderResource.values()) {
            int amount = checkedRandom.betweenInclusive(0, checkedSettings.maximum(resource));
            if (amount > 0) {
                resources.add(new ResourceStack(
                        resource == BuilderResource.WOOL
                                ? teamWool(Objects.requireNonNull(team, "team"))
                                : resource.material(),
                        amount));
            }
        }
        return new ResourceDrop(
                resources,
                checkedRandom.roll(checkedSettings.delayingBlockChance()));
    }

    private static Material teamWool(TeamId team) {
        return switch (team) {
            case RED -> Material.RED_WOOL;
            case BLUE -> Material.BLUE_WOOL;
            case YELLOW -> Material.YELLOW_WOOL;
            case GREEN -> Material.GREEN_WOOL;
        };
    }

    record ResourceStack(Material material, int amount) {
        ResourceStack {
            Objects.requireNonNull(material, "material");
            if (amount <= 0) {
                throw new IllegalArgumentException("Resource amount must be positive");
            }
        }
    }

    record ResourceDrop(List<ResourceStack> resources, boolean delayingBlock) {
        ResourceDrop {
            resources = List.copyOf(Objects.requireNonNull(resources, "resources"));
        }
    }
}
