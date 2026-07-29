package me.jadehypixel.annihilation.scoreboard;

import me.jadehypixel.annihilation.presentation.ServerPresentationSettings;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The sole owner of Annihilation sidebars.
 *
 * <p>Sessions retain one scoreboard, cache visible lines, and are indexed by
 * context and game so ordinary state changes do not scan unrelated players.</p>
 */
public final class AnnihilationScoreboardService implements AutoCloseable {
    private static final String OBJECTIVE_ID = "annihilation";
    private static final List<String> ROW_KEYS = List.of(
            "anni_00", "anni_01", "anni_02", "anni_03", "anni_04",
            "anni_05", "anni_06", "anni_07", "anni_08", "anni_09",
            "anni_10", "anni_11", "anni_12", "anni_13", "anni_14");

    private final JavaPlugin plugin;
    private final ShotbowSidebarRenderer renderer;
    private final Function<Player, SidebarView> resolver;
    private final Supplier<ScoreboardSettings> settings;
    private final Supplier<ServerPresentationSettings> presentation;
    private final Consumer<Scoreboard> teamBinder;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<ScoreboardContext, Set<UUID>> contextViewers =
            new EnumMap<>(ScoreboardContext.class);
    private final Map<UUID, Set<UUID>> gameViewers = new HashMap<>();
    private final BukkitTask timerTask;

    public AnnihilationScoreboardService(
            JavaPlugin plugin,
            ShotbowSidebarRenderer renderer,
            Function<Player, SidebarView> resolver,
            Supplier<ScoreboardSettings> settings,
            Supplier<ServerPresentationSettings> presentation,
            Consumer<Scoreboard> teamBinder
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.resolver = Objects.requireNonNull(resolver, "resolver");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.presentation = Objects.requireNonNull(presentation, "presentation");
        this.teamBinder = Objects.requireNonNull(teamBinder, "teamBinder");
        for (ScoreboardContext context : ScoreboardContext.values()) {
            contextViewers.put(context, new HashSet<>());
        }
        timerTask = Bukkit.getScheduler().runTaskTimer(
                plugin, this::refreshVisibleBossCountdowns, 20L, 20L);
    }

    public void reconcile(Collection<? extends Player> onlinePlayers) {
        requirePrimaryThread();
        Set<UUID> online = new HashSet<>();
        for (Player player : onlinePlayers) {
            online.add(player.getUniqueId());
            refresh(player, true);
        }
        new ArrayList<>(sessions.keySet()).stream()
                .filter(id -> !online.contains(id))
                .forEach(this::remove);
    }

    public void refresh(Player player) {
        refresh(player, false);
    }

    private void refresh(Player player, boolean synchronizeTeams) {
        requirePrimaryThread();
        if (!settings.get().enabled()) {
            remove(player.getUniqueId());
            return;
        }
        SidebarView view = resolver.apply(player);
        Session session = sessions.computeIfAbsent(
                player.getUniqueId(), ignored -> create(player));
        if (synchronizeTeams) {
            teamBinder.accept(session.scoreboard);
        }
        reindex(session, view);
        List<Component> lines = renderer.render(
                view, settings.get(), presentation.get());
        session.render(renderer.title(), lines, view);
        if (player.getScoreboard() != session.scoreboard) {
            player.setScoreboard(session.scoreboard);
        }
    }

    public void refreshContext(ScoreboardContext context) {
        requirePrimaryThread();
        refreshIds(Set.copyOf(contextViewers.get(context)));
    }

    public void refreshGame(UUID gameId) {
        requirePrimaryThread();
        refreshIds(Set.copyOf(gameViewers.getOrDefault(gameId, Set.of())));
    }

    public void remove(UUID playerId) {
        requirePrimaryThread();
        Session removed = sessions.remove(playerId);
        if (removed != null) {
            unindex(removed);
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()
                    && player.getScoreboard() == removed.scoreboard) {
                player.setScoreboard(
                        Bukkit.getScoreboardManager().getMainScoreboard());
            }
        }
    }

    public int sessionCount() {
        return sessions.size();
    }

    private Session create(Player player) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
        teamBinder.accept(scoreboard);
        Objective objective = scoreboard.registerNewObjective(
                OBJECTIVE_ID, Criteria.DUMMY, renderer.title());
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        return new Session(player.getUniqueId(), scoreboard, objective);
    }

    private void refreshIds(Set<UUID> ids) {
        for (UUID playerId : ids) {
            Player player = Bukkit.getPlayer(playerId);
            if (player == null || !player.isOnline()) {
                remove(playerId);
            } else {
                refresh(player);
            }
        }
    }

    private void refreshVisibleBossCountdowns() {
        requirePrimaryThread();
        Set<UUID> countdownViewers = new HashSet<>();
        for (Session session : sessions.values()) {
            if (session.view != null
                    && session.view.boss().countdownVisible()) {
                countdownViewers.add(session.viewerId);
            }
        }
        refreshIds(countdownViewers);
    }

    private void reindex(Session session, SidebarView next) {
        if (session.view != null
                && session.view.context() == next.context()
                && Objects.equals(session.view.gameId(), next.gameId())) {
            return;
        }
        unindex(session);
        contextViewers.get(next.context()).add(session.viewerId);
        if (next.gameId() != null) {
            gameViewers.computeIfAbsent(
                    next.gameId(), ignored -> new HashSet<>())
                    .add(session.viewerId);
        }
    }

    private void unindex(Session session) {
        if (session.view == null) {
            return;
        }
        contextViewers.get(session.view.context()).remove(session.viewerId);
        if (session.view.gameId() != null) {
            Set<UUID> viewers = gameViewers.get(session.view.gameId());
            if (viewers != null) {
                viewers.remove(session.viewerId);
                if (viewers.isEmpty()) {
                    gameViewers.remove(session.view.gameId());
                }
            }
        }
    }

    private void requirePrimaryThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException(
                    "Sidebar state may only be changed on the Paper server thread");
        }
    }

    @Override
    public void close() {
        requirePrimaryThread();
        timerTask.cancel();
        for (Session session : sessions.values()) {
            Player player = Bukkit.getPlayer(session.viewerId);
            if (player != null && player.isOnline()
                    && player.getScoreboard() == session.scoreboard) {
                player.setScoreboard(
                        Bukkit.getScoreboardManager().getMainScoreboard());
            }
        }
        sessions.clear();
        gameViewers.clear();
        contextViewers.values().forEach(Set::clear);
    }

    private static final class Session {
        private final UUID viewerId;
        private final Scoreboard scoreboard;
        private final Objective objective;
        private Component title;
        private List<Component> lines = List.of();
        private SidebarView view;

        private Session(
                UUID viewerId,
                Scoreboard scoreboard,
                Objective objective
        ) {
            this.viewerId = viewerId;
            this.scoreboard = scoreboard;
            this.objective = objective;
        }

        private void render(
                Component nextTitle,
                List<Component> nextLines,
                SidebarView nextView
        ) {
            if (!Objects.equals(title, nextTitle)) {
                objective.displayName(nextTitle);
                title = nextTitle;
            }
            for (int index = 0; index < ROW_KEYS.size(); index++) {
                String key = ROW_KEYS.get(index);
                if (index >= nextLines.size()) {
                    if (index < lines.size()) {
                        scoreboard.resetScores(key);
                    }
                    continue;
                }
                objective.getScore(key).setScore(
                        ROW_KEYS.size() - index);
                if (index >= lines.size()
                        || !Objects.equals(
                        lines.get(index), nextLines.get(index))) {
                    objective.getScore(key).customName(
                            nextLines.get(index));
                }
            }
            lines = List.copyOf(nextLines);
            view = nextView;
        }
    }
}
