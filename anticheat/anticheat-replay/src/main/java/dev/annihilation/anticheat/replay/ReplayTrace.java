package dev.annihilation.anticheat.replay;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import java.util.List;
import java.util.Objects;

public record ReplayTrace(PlayerKey player, WorldKey world, List<ReplayFrame> frames) {
    public ReplayTrace {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(world, "world");
        frames = List.copyOf(Objects.requireNonNull(frames, "frames"));
        if (frames.size() > 100_000 || frames.stream().anyMatch(frame ->
                !frame.priorPosition().world().equals(world))) {
            throw new IllegalArgumentException("replay trace is too large or contains another world");
        }
    }
}
