package me.jadehypixel.annihilation.classes.config;

import me.jadehypixel.annihilation.classes.ClassId;

import java.util.Objects;

public final class ClassConfigService {
    private final ConfigurationSource source;

    public ClassConfigService(ConfigurationSource source) {
        this.source = Objects.requireNonNull(source, "source");
    }

    public ClassConfig forClass(ClassId classId) {
        return new ClassConfig(classId, source);
    }
}
