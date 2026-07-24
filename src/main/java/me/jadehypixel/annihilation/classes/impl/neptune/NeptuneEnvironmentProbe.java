package me.jadehypixel.annihilation.classes.impl.neptune;

import org.bukkit.entity.Player;

import java.util.Objects;

/** Isolates Paper's fluid/weather state so class logic remains deterministically testable. */
interface NeptuneEnvironmentProbe {
    boolean inWater(Player player);

    boolean inLava(Player player);

    boolean underwater(Player player);

    boolean inRain(Player player);

    static NeptuneEnvironmentProbe paper() {
        return new NeptuneEnvironmentProbe() {
            @Override
            public boolean inWater(Player player) {
                return Objects.requireNonNull(player, "player").isInWater();
            }

            @Override
            public boolean inLava(Player player) {
                return Objects.requireNonNull(player, "player").isInLava();
            }

            @Override
            public boolean underwater(Player player) {
                return Objects.requireNonNull(player, "player").isUnderWater();
            }

            @Override
            public boolean inRain(Player player) {
                return Objects.requireNonNull(player, "player").isInRain();
            }
        };
    }
}
