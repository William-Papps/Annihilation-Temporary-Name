package me.jadehypixel.annihilation.game.instance;

import me.jadehypixel.annihilation.classes.ClassId;

import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Instance-scoped temporary kit access and global bans. */
public final class GameKitRules {
    private boolean allKitsUnlocked;
    private final Set<ClassId> bannedKits = new LinkedHashSet<>();
    private final Map<UUID, ClassId> selections = new LinkedHashMap<>();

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

    public synchronized void replaceBannedKits(Set<ClassId> classIds) {
        bannedKits.clear();
        bannedKits.addAll(Set.copyOf(Objects.requireNonNull(
                classIds, "classIds")));
    }

    public synchronized boolean permits(ClassId classId, boolean normallyAccessible) {
        ClassId checked = Objects.requireNonNull(classId, "classId");
        return !bannedKits.contains(checked) && (allKitsUnlocked || normallyAccessible);
    }

    public synchronized boolean select(
            UUID playerId,
            ClassId classId,
            boolean normallyAccessible
    ) {
        if (!permits(classId, normallyAccessible)) {
            return false;
        }
        selections.put(
                Objects.requireNonNull(playerId, "playerId"),
                Objects.requireNonNull(classId, "classId"));
        return true;
    }

    public synchronized void clearSelection(UUID playerId) {
        selections.remove(Objects.requireNonNull(playerId, "playerId"));
    }

    public synchronized Map<UUID, ClassId> selections() {
        return Map.copyOf(selections);
    }

    public synchronized boolean selectionsValid(
            java.util.function.BiPredicate<UUID, ClassId> normallyAccessible
    ) {
        Objects.requireNonNull(normallyAccessible, "normallyAccessible");
        return selections.entrySet().stream().allMatch(entry ->
                permits(
                        entry.getValue(),
                        normallyAccessible.test(
                                entry.getKey(), entry.getValue())));
    }
}
