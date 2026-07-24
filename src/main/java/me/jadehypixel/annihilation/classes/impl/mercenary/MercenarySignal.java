package me.jadehypixel.annihilation.classes.impl.mercenary;

import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;

@FunctionalInterface
interface MercenarySignal {
    String SIGNAL_TAG = "anni_mercenary_mark_signal";

    void launch(Player target);

    static MercenarySignal creeperFirework() {
        return target -> {
            Firework firework = target.getWorld().spawn(target.getLocation(), Firework.class);
            firework.addScoreboardTag(SIGNAL_TAG);
            FireworkMeta meta = firework.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder()
                    .with(FireworkEffect.Type.CREEPER)
                    .withColor(Color.LIME)
                    .build());
            meta.setPower(1);
            firework.setFireworkMeta(meta);
        };
    }
}
