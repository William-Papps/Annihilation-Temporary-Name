package me.jadehypixel.annihilation.classes.impl.wizard;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WizardSpellImmunityTrackerTest {
    @Test
    void immunityIsPerTargetAndSpellButSharedAcrossWizardCasters() {
        AtomicLong now = new AtomicLong();
        WizardSpellImmunityTracker tracker = new WizardSpellImmunityTracker(now::get);
        UUID target = UUID.randomUUID();
        UUID otherTarget = UUID.randomUUID();

        tracker.mark(target, WizardSpell.ARCANE_BOLT, Duration.ofSeconds(20));

        assertTrue(tracker.isImmune(target, WizardSpell.ARCANE_BOLT));
        assertFalse(tracker.isImmune(target, WizardSpell.INFERNO));
        assertFalse(tracker.isImmune(otherTarget, WizardSpell.ARCANE_BOLT));
        assertEquals(1, tracker.activeCount());
    }

    @Test
    void exactDeadlineAndLifecycleClearsReleaseImmunity() {
        AtomicLong now = new AtomicLong();
        WizardSpellImmunityTracker tracker = new WizardSpellImmunityTracker(now::get);
        UUID target = UUID.randomUUID();
        tracker.mark(target, WizardSpell.INFERNO, Duration.ofSeconds(20));
        tracker.mark(target, WizardSpell.VOID_BOLT, Duration.ofSeconds(20));

        now.set(Duration.ofSeconds(20).toNanos());
        assertFalse(tracker.isImmune(target, WizardSpell.INFERNO));
        assertEquals(0, tracker.activeCount());

        tracker.mark(target, WizardSpell.ARCANE_BOLT, Duration.ofSeconds(20));
        tracker.clear(target);
        assertFalse(tracker.isImmune(target, WizardSpell.ARCANE_BOLT));
    }
}
