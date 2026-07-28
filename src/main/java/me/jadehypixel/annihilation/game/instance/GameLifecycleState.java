package me.jadehypixel.annihilation.game.instance;

/** Lifecycle of one registered game, independent of phase progression. */
public enum GameLifecycleState {
    PREPARING,
    LOBBY,
    COUNTDOWN,
    RUNNING,
    ENDING,
    ENDED,
    ABANDONED,
    FAILED;

    public boolean terminal() {
        return this == ENDED || this == ABANDONED || this == FAILED;
    }
}
