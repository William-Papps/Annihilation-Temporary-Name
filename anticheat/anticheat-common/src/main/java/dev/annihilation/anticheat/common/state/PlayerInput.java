package dev.annihilation.anticheat.common.state;

public record PlayerInput(boolean forward, boolean backward, boolean left, boolean right,
                          boolean jump, boolean shift, boolean sprint) {
    public static final PlayerInput NONE = new PlayerInput(false, false, false, false, false, false, false);

    public float forwardAxis() {
        return (forward ? 1.0F : 0.0F) - (backward ? 1.0F : 0.0F);
    }

    public float strafeAxis() {
        return (left ? 1.0F : 0.0F) - (right ? 1.0F : 0.0F);
    }
}
