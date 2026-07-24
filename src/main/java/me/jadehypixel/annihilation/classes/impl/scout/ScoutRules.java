package me.jadehypixel.annihilation.classes.impl.scout;

import java.util.Optional;

final class ScoutRules {
    private ScoutRules() {
    }

    static Optional<GrappleBlockReason> grappleBlockReason(
            boolean onFire,
            boolean slowed,
            boolean immobilized,
            boolean inDeepWater,
            boolean combatTagged
    ) {
        if (onFire) {
            return Optional.of(GrappleBlockReason.ON_FIRE);
        }
        if (slowed) {
            return Optional.of(GrappleBlockReason.SLOWED);
        }
        if (immobilized) {
            return Optional.of(GrappleBlockReason.IMMOBILIZED);
        }
        if (inDeepWater) {
            return Optional.of(GrappleBlockReason.DEEP_WATER);
        }
        if (combatTagged) {
            return Optional.of(GrappleBlockReason.COMBAT_TAGGED);
        }
        return Optional.empty();
    }

    enum GrappleBlockReason {
        ON_FIRE("You cannot Grapple while on fire."),
        SLOWED("You cannot Grapple while slowed."),
        IMMOBILIZED("You cannot Grapple while immobilized."),
        DEEP_WATER("You cannot Grapple in deep water."),
        COMBAT_TAGGED("You cannot Grapple while combat tagged.");

        private final String message;

        GrappleBlockReason(String message) {
            this.message = message;
        }

        String message() {
            return message;
        }
    }
}
