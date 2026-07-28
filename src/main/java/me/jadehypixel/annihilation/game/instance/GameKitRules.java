package me.jadehypixel.annihilation.game.instance;

import me.jadehypixel.annihilation.classes.ClassId;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/** Instance-scoped temporary kit access and global bans. */
public final class GameKitRules {
    private boolean allKitsUnlocked;
    private final Set<ClassId> bannedKits = new LinkedHashSet<>();

    public GameKitRules(boolean allKitsUnlocked, Set<ClassId> bannedKits) {
        this.allKitsUnlocked = allKitsUnlocked;
        this.bannedKits.addAll(Set.copyOf(Objects.requireNonNull(
                bannedKits, "bannedKits")));
    }

    public synchronized boolean allKitsUnlocked() {
        return allKitsUnlocked;
    }

    public synchronized void setAllKitsUnlocked(boolean allKitsUnlocked) {
        this.allKitsUnlocked = allKitsUnlocked;
    }

    public synchronized boolean ban(ClassId classId) {
        return bannedKits.add(Objects.requireNonNull(classId, "classId"));
    }

    public synchronized boolean unban(ClassId classId) {
        return bannedKits.remove(Objects.requireNonNull(classId, "classId"));
    }

    public synchronized boolean isBanned(ClassId classId) {
        return bannedKits.contains(Objects.requireNonNull(classId, "classId"));
    }

    public synchronized Set<ClassId> bannedKits() {
        return Set.copyOf(bannedKits);
    }

    public synchronized boolean permits(ClassId classId, boolean normallyAccessible) {
        ClassId checked = Objects.requireNonNull(classId, "classId");
        return !bannedKits.contains(checked) && (allKitsUnlocked || normallyAccessible);
    }
}
