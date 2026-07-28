package dev.annihilation.anticheat.bridge;

import dev.annihilation.anticheat.api.AbilityDomain;
import dev.annihilation.anticheat.api.AbilityWindowRequest;
import dev.annihilation.anticheat.api.BlockInteractionModifierRequest;
import dev.annihilation.anticheat.api.CollisionModifierRequest;
import dev.annihilation.anticheat.api.CombatModifierRequest;
import dev.annihilation.anticheat.api.MiningModifierRequest;
import dev.annihilation.anticheat.api.MovementModifierRequest;
import dev.annihilation.anticheat.api.TeleportRequest;
import dev.annihilation.anticheat.api.TrustedServerAction;
import dev.annihilation.anticheat.api.VelocityRequest;
import java.util.List;

final class TrustedActionPolicy {
    Decision evaluate(DetectionFamily family, List<TrustedServerAction> actions) {
        List<String> applicable = actions.stream()
                .filter(action -> applies(family, action))
                .map(TrustedActionPolicy::describe)
                .toList();
        return new Decision(!applicable.isEmpty(), applicable);
    }

    private static boolean applies(DetectionFamily family, TrustedServerAction action) {
        return switch (family) {
            case MOVEMENT -> action instanceof TeleportRequest
                    || action instanceof VelocityRequest
                    || action instanceof MovementModifierRequest
                    || action instanceof CollisionModifierRequest
                    || action instanceof AbilityWindowRequest window
                    && window.domains().contains(AbilityDomain.MOVEMENT_PREDICTION);
            case REACH -> action instanceof CombatModifierRequest;
            case FAST_BREAK -> action instanceof MiningModifierRequest
                    || action instanceof BlockInteractionModifierRequest;
        };
    }

    static String describe(TrustedServerAction action) {
        return action.source().plugin() + ":" + action.source().mechanic()
                + ":" + action.getClass().getSimpleName();
    }

    record Decision(boolean suppressed, List<String> reasons) {
        Decision {
            reasons = List.copyOf(reasons);
            if (suppressed != !reasons.isEmpty()) {
                throw new IllegalArgumentException("suppression and reasons disagree");
            }
        }
    }
}
