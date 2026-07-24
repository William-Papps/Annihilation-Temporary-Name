package me.jadehypixel.annihilation.combat;

import java.util.Objects;

public record ClassDamage(
        double amount,
        DamageKind kind,
        boolean canCritical,
        boolean inheritsStrength,
        boolean awardsKillCredit
) {
    public ClassDamage {
        if (!Double.isFinite(amount) || amount < 0.0D) {
            throw new IllegalArgumentException("amount must be finite and non-negative");
        }
        kind = Objects.requireNonNull(kind, "kind");
    }
}
