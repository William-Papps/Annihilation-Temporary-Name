package me.jadehypixel.annihilation.visibility;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.RenderType;
import org.bukkit.scoreboard.Scoreboard;

import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Owns a per-viewer below-name objective and safely restores the previous display.
 */
public final class HealthDisplaySession implements AutoCloseable {
    private final Player viewer;
    private final String objectiveName;
    private final Component displayName;
    private Scoreboard scoreboard;
    private Objective objective;
    private Objective previousBelowName;
    private Set<String> displayedEntries = Set.of();
    private boolean closed;

    public HealthDisplaySession(
            Player viewer,
            String objectiveName,
            Component displayName
    ) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        String checkedName = Objects.requireNonNull(objectiveName, "objectiveName").trim();
        if (checkedName.isEmpty()) {
            throw new IllegalArgumentException("objectiveName cannot be blank");
        }
        this.objectiveName = checkedName;
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        bind(this.viewer.getScoreboard());
    }

    private void bind(Scoreboard nextScoreboard) {
        scoreboard = Objects.requireNonNull(nextScoreboard, "scoreboard");
        previousBelowName = scoreboard.getObjective(DisplaySlot.BELOW_NAME);
        if (scoreboard.getObjective(objectiveName) != null) {
            throw new IllegalStateException("Scoreboard objective already exists: " + objectiveName);
        }
        objective = scoreboard.registerNewObjective(
                objectiveName,
                Criteria.DUMMY,
                displayName,
                RenderType.INTEGER);
        objective.setDisplaySlot(DisplaySlot.BELOW_NAME);
    }

    public void refresh(
            Collection<? extends Player> candidates,
            Predicate<Player> visible,
            ToIntFunction<Player> score
    ) {
        ensureOpen();
        rebindIfNeeded();
        Collection<? extends Player> checkedCandidates =
                Objects.requireNonNull(candidates, "candidates");
        Predicate<Player> checkedVisible = Objects.requireNonNull(visible, "visible");
        ToIntFunction<Player> checkedScore = Objects.requireNonNull(score, "score");
        Set<String> currentEntries = new HashSet<>();
        for (Player candidate : checkedCandidates) {
            if (!checkedVisible.test(candidate)) {
                continue;
            }
            String entry = candidate.getName();
            objective.getScore(entry).setScore(checkedScore.applyAsInt(candidate));
            currentEntries.add(entry);
        }
        for (String staleEntry : displayedEntries) {
            if (!currentEntries.contains(staleEntry)) {
                objective.getScore(staleEntry).resetScore();
            }
        }
        displayedEntries = Set.copyOf(currentEntries);
    }

    public Objective objective() {
        ensureOpen();
        rebindIfNeeded();
        return objective;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        detach();
    }

    private void rebindIfNeeded() {
        Scoreboard current = viewer.getScoreboard();
        if (current == scoreboard) {
            return;
        }
        detach();
        displayedEntries = Set.of();
        bind(current);
    }

    private void detach() {
        if (objective == null || objective.getScoreboard() == null) {
            return;
        }
        for (String entry : displayedEntries) {
            objective.getScore(entry).resetScore();
        }
        objective.unregister();
        if (previousBelowName != null && previousBelowName.getScoreboard() != null) {
            previousBelowName.setDisplaySlot(DisplaySlot.BELOW_NAME);
        }
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("Health display session is closed");
        }
    }
}
