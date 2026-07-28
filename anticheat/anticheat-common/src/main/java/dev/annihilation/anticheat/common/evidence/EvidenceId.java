package dev.annihilation.anticheat.common.evidence;

import java.util.Objects;
import java.util.regex.Pattern;

public record EvidenceId(String value) {
    private static final Pattern VALID = Pattern.compile("E-[A-Z0-9]{8,32}");

    public EvidenceId {
        value = Objects.requireNonNull(value, "value");
        if (!VALID.matcher(value).matches()) {
            throw new IllegalArgumentException("invalid evidence id");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
