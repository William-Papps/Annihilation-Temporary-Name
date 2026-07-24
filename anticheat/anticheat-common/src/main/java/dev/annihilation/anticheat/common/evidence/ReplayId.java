package dev.annihilation.anticheat.common.evidence;

import java.util.Objects;
import java.util.regex.Pattern;

public record ReplayId(String value) {
    private static final Pattern VALID = Pattern.compile("R-[A-Z0-9]{8,32}");

    public ReplayId {
        value = Objects.requireNonNull(value, "value");
        if (!VALID.matcher(value).matches()) {
            throw new IllegalArgumentException("invalid replay id");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
