package me.jadehypixel.annihilation.game;

import java.util.Objects;
import java.util.Optional;

/**
 * Phase state only; it deliberately does not invent phase durations.
 */
public final class GamePhaseState {
    private GamePhase current;

    public Optional<GamePhase> current() {
        return Optional.ofNullable(current);
    }

    public GamePhase startRound() {
        current = GamePhase.PHASE_1;
        return current;
    }

    public Optional<GamePhase> advance() {
        if (current == null) {
            throw new IllegalStateException("Cannot advance phases outside a round");
        }
        if (current == GamePhase.PHASE_5) {
            return Optional.empty();
        }
        current = GamePhase.values()[current.ordinal() + 1];
        return Optional.of(current);
    }

    public void set(GamePhase phase) {
        GamePhase checked = Objects.requireNonNull(phase, "phase");
        if (current != null && checked.number() < current.number()) {
            throw new IllegalArgumentException("A running round cannot move to an earlier phase");
        }
        current = checked;
    }

    public void endRound() {
        current = null;
    }
}
