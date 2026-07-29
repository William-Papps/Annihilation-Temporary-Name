package me.jadehypixel.annihilation.classes.cooldown;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.Objects;

public final class CooldownDisplay {
    private final CooldownFormatter formatter = new CooldownFormatter();

    public void show(Player player, String abilityName, Duration remaining) {
        String checkedName = Objects.requireNonNull(abilityName, "abilityName").trim();
        if (checkedName.isEmpty()) {
            throw new IllegalArgumentException("abilityName cannot be blank");
        }
        Objects.requireNonNull(player, "player").sendActionBar(
                Component.text(
                        formatter.remainingText(remaining),
                        NamedTextColor.YELLOW));
    }
}
