package me.jadehypixel.annihilation.classes.impl.riftwalker;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

final class RiftDestinationResolver {
    private final ClassEnvironment environment;
    private final RiftWalkerSettings settings;
    private final RiftLandingResolver landingResolver;

    RiftDestinationResolver(
            ClassEnvironment environment,
            RiftWalkerSettings settings,
            RiftLandingResolver landingResolver
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.landingResolver = Objects.requireNonNull(landingResolver, "landingResolver");
    }

    List<RiftDestination> available(Player caster) {
        Optional<TeamId> team = environment.teams().teamOf(caster.getUniqueId());
        if (team.isEmpty()) {
            return List.of();
        }
        List<RiftDestination> destinations = new ArrayList<>();
        if (environment.nexuses().snapshot(
                caster.getUniqueId(), team.orElseThrow()).isPresent()) {
            destinations.add(RiftDestination.base(team.orElseThrow()));
        }
        Arrays.stream(TeamId.values())
                .filter(candidate -> candidate != team.orElseThrow())
                .filter(candidate -> environment.nexuses().snapshot(
                        caster.getUniqueId(), candidate).isPresent())
                .forEach(candidate -> destinations.add(RiftDestination.enemyLand(candidate)));
        environment.plugin().getServer().getOnlinePlayers().stream()
                .filter(target -> !target.equals(caster))
                .filter(target -> environment.teams().areAllies(
                        caster.getUniqueId(), target.getUniqueId()))
                .filter(target -> isEligiblePlayerTarget(caster, target))
                .sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER))
                .map(target -> RiftDestination.player(target.getUniqueId()))
                .forEach(destinations::add);
        return List.copyOf(destinations);
    }

    RiftDestinationResult resolve(Player caster, RiftDestination destination) {
        Optional<TeamId> casterTeam = environment.teams().teamOf(caster.getUniqueId());
        if (casterTeam.isEmpty()) {
            return RiftDestinationResult.failure(RiftDestinationResult.Failure.NOT_ON_TEAM);
        }
        return switch (destination.type()) {
            case PLAYER -> resolvePlayer(caster, destination.playerId());
            case BASE -> resolveBase(
                    caster, casterTeam.orElseThrow(), destination.teamId());
            case ENEMY_LAND -> resolveEnemyLand(
                    caster, casterTeam.orElseThrow(), destination.teamId());
        };
    }

    private RiftDestinationResult resolvePlayer(Player caster, java.util.UUID targetId) {
        Player target = environment.plugin().getServer().getPlayer(targetId);
        if (target == null || !isEligiblePlayerTarget(caster, target)) {
            return RiftDestinationResult.failure(
                    RiftDestinationResult.Failure.TARGET_UNAVAILABLE);
        }
        if (!environment.teams().areAllies(caster.getUniqueId(), targetId)) {
            return RiftDestinationResult.failure(
                    RiftDestinationResult.Failure.TARGET_NOT_ALLY);
        }
        Location location = target.getLocation();
        if (RiftWalkerRules.isNearAnyNexus(
                location, nexusSnapshots(caster), settings.nexusExclusionRadius())) {
            return RiftDestinationResult.failure(
                    RiftDestinationResult.Failure.TARGET_NEAR_NEXUS);
        }
        return RiftDestinationResult.success(location, target);
    }

    private boolean isEligiblePlayerTarget(Player caster, Player target) {
        Location location = target.getLocation();
        return target.isOnline()
                && target.isValid()
                && !target.isDead()
                && target.getGameMode() != GameMode.SPECTATOR
                && caster.getWorld().equals(target.getWorld())
                && environment.teams().areAllies(
                caster.getUniqueId(), target.getUniqueId())
                && environment.regions().isInsidePlayableMap(location)
                && !environment.regions().isProtectedFor(
                target.getUniqueId(), location)
                && !target.isInvisible()
                && !target.hasPotionEffect(PotionEffectType.INVISIBILITY)
                && caster.canSee(target);
    }

    private RiftDestinationResult resolveBase(
            Player caster,
            TeamId casterTeam,
            TeamId requestedTeam
    ) {
        if (casterTeam != requestedTeam) {
            return RiftDestinationResult.failure(
                    RiftDestinationResult.Failure.BASE_UNAVAILABLE);
        }
        return environment.nexuses().snapshot(
                        caster.getUniqueId(), casterTeam)
                .map(snapshot -> RiftDestinationResult.success(
                        snapshot.warpDestination(), null))
                .orElseGet(() -> RiftDestinationResult.failure(
                        RiftDestinationResult.Failure.BASE_UNAVAILABLE));
    }

    private RiftDestinationResult resolveEnemyLand(
            Player caster,
            TeamId casterTeam,
            TeamId enemyTeam
    ) {
        if (casterTeam == enemyTeam) {
            return RiftDestinationResult.failure(
                    RiftDestinationResult.Failure.NOT_ENEMY_TERRITORY);
        }
        if (caster.getWorld().getName().toLowerCase(Locale.ROOT).contains("skylands")) {
            return RiftDestinationResult.failure(
                    RiftDestinationResult.Failure.ENEMY_LAND_DISABLED);
        }
        Optional<NexusSnapshot> snapshot = environment.nexuses().snapshot(
                caster.getUniqueId(), enemyTeam);
        if (snapshot.isEmpty()) {
            return RiftDestinationResult.failure(
                    RiftDestinationResult.Failure.ENEMY_LAND_UNAVAILABLE);
        }
        return landingResolver.enemyLand(
                        snapshot.orElseThrow(),
                        settings.enemyLandDistance(),
                        settings.landingHorizontalSearch(),
                        settings.landingVerticalSearch())
                .filter(environment.regions()::isInsidePlayableMap)
                .map(location -> RiftDestinationResult.success(location, null))
                .orElseGet(() -> RiftDestinationResult.failure(
                        RiftDestinationResult.Failure.ENEMY_LAND_UNAVAILABLE));
    }

    private List<NexusSnapshot> nexusSnapshots(Player caster) {
        return Arrays.stream(TeamId.values())
                .map(team -> environment.nexuses().snapshot(
                        caster.getUniqueId(), team))
                .flatMap(Optional::stream)
                .toList();
    }
}
