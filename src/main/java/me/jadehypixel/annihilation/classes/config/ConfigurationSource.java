package me.jadehypixel.annihilation.classes.config;

@FunctionalInterface
public interface ConfigurationSource {
    Object get(String path);
}
