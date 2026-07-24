package me.jadehypixel.annihilation.classes;

import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.ResourceLifetime;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.unlock.DefaultUnlock;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.classes.unlock.RankUnlock;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerClassServiceTest {
    @Test
    void selectionDoesNotChangeTheActiveClassUntilActivationBoundary() {
        TrackingClass civilian = new TrackingClass(metadata(OfficialClassIds.CIVILIAN, "Civilian"));
        TrackingClass miner = new TrackingClass(metadata(OfficialClassIds.MINER, "Miner"));
        PlayerClassService service = service(civilian, miner);
        UUID player = UUID.randomUUID();

        assertEquals(OfficialClassIds.CIVILIAN, service.selected(player));
        assertTrue(service.activateSelected(player));
        service.select(player, OfficialClassIds.MINER);

        assertEquals(OfficialClassIds.CIVILIAN, service.active(player).orElseThrow());
        assertEquals(OfficialClassIds.MINER, service.selected(player));

        assertTrue(service.activateSelected(player));
        assertEquals(OfficialClassIds.MINER, service.active(player).orElseThrow());
        assertEquals(List.of(UnequipReason.CLASS_CHANGE), civilian.unequipReasons);
        assertEquals(1, miner.equipCount);
    }

    @Test
    void classChangeCleansClassResourcesButPreservesRoundObjects() {
        TrackingClass civilian = new TrackingClass(metadata(OfficialClassIds.CIVILIAN, "Civilian"));
        TrackingClass miner = new TrackingClass(metadata(OfficialClassIds.MINER, "Miner"));
        PlayerClassService service = service(civilian, miner);
        UUID player = UUID.randomUUID();
        AtomicInteger cleaned = new AtomicInteger();
        service.activate(player, OfficialClassIds.CIVILIAN);
        service.runtime(player).track(ResourceLifetime.ACTIVE_CLASS, cleaned::incrementAndGet);
        service.runtime(player).track(ResourceLifetime.ROUND, cleaned::incrementAndGet);

        service.activate(player, OfficialClassIds.MINER);

        assertEquals(1, cleaned.get());
        assertEquals(2, service.runtime(player).activeResourceCount());
        service.deactivate(player, UnequipReason.ROUND_END);
        assertEquals(2, cleaned.get());
    }

    @Test
    void deathDeactivatesButKeepsSelectionForRespawn() {
        TrackingClass civilian = new TrackingClass(metadata(OfficialClassIds.CIVILIAN, "Civilian"));
        PlayerClassService service = service(civilian);
        UUID player = UUID.randomUUID();
        service.activateSelected(player);

        assertTrue(service.deactivate(player, UnequipReason.DEATH));

        assertTrue(service.active(player).isEmpty());
        assertEquals(OfficialClassIds.CIVILIAN, service.selected(player));
        assertEquals(List.of(UnequipReason.DEATH), civilian.unequipReasons);
        assertTrue(service.activateSelected(player));
        assertEquals(2, civilian.equipCount);
    }

    @Test
    void equipFailureLeavesNoHalfActiveClassAndCleansResources() {
        TrackingClass civilian = new TrackingClass(metadata(OfficialClassIds.CIVILIAN, "Civilian"));
        civilian.failOnEquip = true;
        PlayerClassService service = service(civilian);
        UUID player = UUID.randomUUID();

        assertThrows(IllegalStateException.class,
                () -> service.activate(player, OfficialClassIds.CIVILIAN));

        assertTrue(service.active(player).isEmpty());
        assertEquals(0, service.runtime(player).activeResourceCount());
    }

    @Test
    void activatingTheAlreadyActiveClassIsANoOp() {
        TrackingClass civilian = new TrackingClass(metadata(OfficialClassIds.CIVILIAN, "Civilian"));
        PlayerClassService service = service(civilian);
        UUID player = UUID.randomUUID();

        assertTrue(service.activateSelected(player));
        assertFalse(service.activateSelected(player));
        assertEquals(1, civilian.equipCount);
    }

    @Test
    void rejectsSelectionAndDirectActivationWhenAccessIsMissing() {
        TrackingClass civilian = new TrackingClass(metadata(OfficialClassIds.CIVILIAN, "Civilian"));
        ClassMetadata lockedMetadata = new ClassMetadata(
                OfficialClassIds.WARRIOR,
                "Warrior",
                "minecraft:stone_sword",
                "Test class",
                List.of("Test class."),
                new RankUnlock(2_000),
                List.of(ClassSource.of("Official wiki", "https://wiki.shotbow.net/Warrior")));
        TrackingClass warrior = new TrackingClass(lockedMetadata);
        ClassRegistry registry = new ClassRegistry().register(civilian).register(warrior);
        registry.freeze();
        PlayerClassService service = new PlayerClassService(
                registry,
                OfficialClassIds.CIVILIAN,
                playerId -> new PlayerClassAccess(0, Set.of(), Set.of(), false));
        UUID player = UUID.randomUUID();

        assertTrue(service.canUse(player, OfficialClassIds.CIVILIAN));
        assertFalse(service.canUse(player, OfficialClassIds.WARRIOR));
        assertThrows(IllegalStateException.class,
                () -> service.select(player, OfficialClassIds.WARRIOR));
        assertThrows(IllegalStateException.class,
                () -> service.activate(player, OfficialClassIds.WARRIOR));
        assertTrue(service.active(player).isEmpty());
    }

    private static PlayerClassService service(TrackingClass... classes) {
        ClassRegistry registry = new ClassRegistry();
        registry.registerAll(List.of(classes));
        registry.freeze();
        return new PlayerClassService(registry, OfficialClassIds.CIVILIAN);
    }

    private static ClassMetadata metadata(ClassId id, String displayName) {
        return new ClassMetadata(
                id,
                displayName,
                "minecraft:brick",
                "Test class",
                List.of("Test class."),
                new DefaultUnlock(),
                List.of(ClassSource.of("Official wiki", "https://wiki.shotbow.net/Annihilation"))
        );
    }

    private static final class TrackingClass implements AnnihilationClass {
        private final ClassMetadata metadata;
        private final List<UnequipReason> unequipReasons = new ArrayList<>();
        private int equipCount;
        private boolean failOnEquip;

        private TrackingClass(ClassMetadata metadata) {
            this.metadata = metadata;
        }

        @Override
        public ClassMetadata metadata() {
            return metadata;
        }

        @Override
        public void onEquip(ClassPlayerContext player) {
            equipCount++;
            player.runtime().track(ResourceLifetime.ACTIVE_CLASS, () -> { });
            if (failOnEquip) {
                throw new IllegalStateException("expected");
            }
        }

        @Override
        public void onUnequip(ClassPlayerContext player, UnequipReason reason) {
            unequipReasons.add(reason);
        }
    }
}
