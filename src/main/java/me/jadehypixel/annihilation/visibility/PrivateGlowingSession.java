package me.jadehypixel.annihilation.visibility;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Owns a client-only Glowing view for one viewer without changing global entity state. */
public final class PrivateGlowingSession implements AutoCloseable {
    private final Player viewer;
    private final List<LivingEntity> targets;
    private final Presenter presenter;
    private boolean closed;

    public PrivateGlowingSession(
            Player viewer,
            Collection<? extends LivingEntity> targets,
            int durationTicks,
            Presenter presenter
    ) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        if (durationTicks <= 0) {
            throw new IllegalArgumentException("durationTicks must be positive");
        }
        this.presenter = Objects.requireNonNull(presenter, "presenter");
        Map<UUID, LivingEntity> uniqueTargets = new LinkedHashMap<>();
        Objects.requireNonNull(targets, "targets").forEach(target -> {
            LivingEntity checked = Objects.requireNonNull(target, "target");
            uniqueTargets.putIfAbsent(checked.getUniqueId(), checked);
        });
        this.targets = List.copyOf(uniqueTargets.values());
        this.targets.forEach(target -> this.presenter.show(
                this.viewer, target, durationTicks));
    }

    public int targetCount() {
        return targets.size();
    }

    public boolean isClosed() {
        return closed;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        targets.forEach(target -> presenter.restore(viewer, target));
    }

    public interface Presenter {
        void show(Player viewer, LivingEntity target, int durationTicks);

        void restore(Player viewer, LivingEntity target);

        static Presenter paper() {
            return new Presenter() {
                @Override
                public void show(Player viewer, LivingEntity target, int durationTicks) {
                    viewer.sendPotionEffectChange(target, new PotionEffect(
                            PotionEffectType.GLOWING,
                            durationTicks,
                            0,
                            false,
                            false,
                            false));
                }

                @Override
                public void restore(Player viewer, LivingEntity target) {
                    PotionEffect genuine = target.getPotionEffect(PotionEffectType.GLOWING);
                    if (genuine == null) {
                        viewer.sendPotionEffectChangeRemove(target, PotionEffectType.GLOWING);
                    } else {
                        viewer.sendPotionEffectChange(target, genuine);
                    }
                }
            };
        }
    }
}
