package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.map.MapTemplateRegistry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Produces viewer-filtered browser snapshots from the authoritative registry. */
public final class GameBrowserDirectory {
    private final GameInstanceManager games;
    private final MapTemplateRegistry maps;
    private final Supplier<List<GameBrowserEntry>> externalEntries;
    private final Predicate<GameBrowserEntry> externalCurrent;

    public GameBrowserDirectory(
            GameInstanceManager games,
            MapTemplateRegistry maps
    ) {
        this(games, maps, List::of, ignored -> false);
    }

    public GameBrowserDirectory(
            GameInstanceManager games,
            MapTemplateRegistry maps,
            Supplier<List<GameBrowserEntry>> externalEntries,
            Predicate<GameBrowserEntry> externalCurrent
    ) {
        this.games = Objects.requireNonNull(games, "games");
        this.maps = Objects.requireNonNull(maps, "maps");
        this.externalEntries = Objects.requireNonNull(
                externalEntries, "externalEntries");
        this.externalCurrent = Objects.requireNonNull(
                externalCurrent, "externalCurrent");
    }

    public List<GameBrowserEntry> entriesFor(UUID viewerId, boolean bypass) {
        UUID checkedViewer = Objects.requireNonNull(viewerId, "viewerId");
        List<GameBrowserEntry> entries = new ArrayList<>();
        for (GameInstance game : games.games()) {
            if (!game.canView(checkedViewer, bypass)) {
                continue;
            }
            rejoinEntry(game, checkedViewer).ifPresent(entries::add);
            entry(game).ifPresent(entries::add);
        }
        entries.addAll(externalEntries.get());
        entries.sort(Comparator
                .comparing(GameBrowserEntry::type)
                .thenComparing(GameBrowserEntry::gameDisplayId));
        return List.copyOf(entries);
    }

    public boolean isCurrent(
            GameBrowserEntry expected,
            UUID viewerId,
            boolean bypass
    ) {
        GameBrowserEntry checkedExpected = Objects.requireNonNull(
                expected, "expected");
        if (checkedExpected.action() == GameBrowserEntry.Action.REJOIN) {
            return games.find(checkedExpected.gameId())
                    .filter(game -> game.canView(
                            Objects.requireNonNull(viewerId, "viewerId"),
                            bypass))
                    .flatMap(game -> rejoinEntry(game, viewerId))
                    .filter(current ->
                            current.type() == checkedExpected.type()
                                    && current.lifecycle()
                                    == checkedExpected.lifecycle())
                    .isPresent();
        }
        boolean registeredGameMatches = games.find(checkedExpected.gameId())
                .filter(game -> game.canView(
                        Objects.requireNonNull(viewerId, "viewerId"), bypass))
                .flatMap(this::entry)
                .filter(current ->
                        current.type() == checkedExpected.type()
                                && current.action() == checkedExpected.action()
                                && current.lifecycle()
                                == checkedExpected.lifecycle())
                .isPresent();
        return registeredGameMatches || externalCurrent.test(checkedExpected);
    }

    public Optional<GameInstance> find(UUID gameId) {
        return games.find(Objects.requireNonNull(gameId, "gameId"));
    }

    public int joinableHostedGameCount() {
        return (int) games.games(GameCategory.HOSTED).stream()
                .filter(game -> game.visibility() == GameVisibility.PUBLIC)
                .filter(game -> game.lifecycle()
                        != GameLifecycleState.RUNNING
                        || game.allowLateJoining())
                .filter(game -> browserLifecycle(game.lifecycle()))
                .count();
    }

    private Optional<GameBrowserEntry> entry(GameInstance game) {
        String mapName = maps.require(game.mapTemplateId()).displayName();
        int players = game.participants().size() + game.spectators().size();
        if (game.category() == GameCategory.PUBLIC) {
            if (game.lifecycle() == GameLifecycleState.LOBBY
                    || game.lifecycle() == GameLifecycleState.COUNTDOWN) {
                return Optional.of(new GameBrowserEntry(
                        GameBrowserEntry.Type.VOTING,
                        game.id(),
                        game.displayId(),
                        mapName,
                        game.category(),
                        game.lifecycle(),
                        game.visibility(),
                        game.hostId(),
                        players,
                        game.lifecycle() == GameLifecycleState.COUNTDOWN
                                ? "Starting soon"
                                : "Voting open",
                        GameBrowserEntry.Action.JOIN_VOTING));
            }
            if (game.lifecycle() == GameLifecycleState.RUNNING
                    || game.lifecycle() == GameLifecycleState.ENDING) {
                return Optional.of(new GameBrowserEntry(
                        GameBrowserEntry.Type.PUBLIC_GAME,
                        game.id(),
                        game.displayId(),
                        mapName,
                        game.category(),
                        game.lifecycle(),
                        game.visibility(),
                        game.hostId(),
                        players,
                        publicStatus(game),
                        GameBrowserEntry.Action.JOIN_GAME));
            }
            return Optional.empty();
        }
        if (!browserLifecycle(game.lifecycle())) {
            return Optional.empty();
        }
        return Optional.of(new GameBrowserEntry(
                GameBrowserEntry.Type.HOSTED_GAME,
                game.id(),
                game.displayId(),
                mapName,
                game.category(),
                game.lifecycle(),
                game.visibility(),
                game.hostId(),
                players,
                hostedStatus(game.lifecycle()),
                GameBrowserEntry.Action.JOIN_GAME));
    }

    private Optional<GameBrowserEntry> rejoinEntry(
            GameInstance game,
            UUID viewerId
    ) {
        if (game.lifecycle() != GameLifecycleState.RUNNING
                || game.rejoins().find(viewerId).isEmpty()) {
            return Optional.empty();
        }
        String mapName = maps.require(game.mapTemplateId()).displayName();
        return Optional.of(new GameBrowserEntry(
                GameBrowserEntry.Type.REJOIN,
                game.id(),
                game.displayId(),
                mapName,
                game.category(),
                game.lifecycle(),
                game.visibility(),
                game.hostId(),
                game.participants().size() + game.spectators().size(),
                "Saved match state",
                GameBrowserEntry.Action.REJOIN));
    }

    private static String publicStatus(GameInstance game) {
        if (game.lifecycle() == GameLifecycleState.ENDING) {
            return "Ending";
        }
        return game.phases().current()
                .map(GamePhase::number)
                .map(phase -> "Phase " + phase)
                .orElse("Running");
    }

    private static String hostedStatus(GameLifecycleState lifecycle) {
        return switch (lifecycle) {
            case PREPARING, LOBBY -> "Lobby";
            case COUNTDOWN -> "Starting soon";
            case RUNNING -> "In progress";
            case ENDING -> "Ending";
            case ENDED, ABANDONED, FAILED -> "Unavailable";
        };
    }

    private static boolean browserLifecycle(GameLifecycleState lifecycle) {
        return lifecycle == GameLifecycleState.PREPARING
                || lifecycle == GameLifecycleState.LOBBY
                || lifecycle == GameLifecycleState.COUNTDOWN
                || lifecycle == GameLifecycleState.RUNNING;
    }
}
