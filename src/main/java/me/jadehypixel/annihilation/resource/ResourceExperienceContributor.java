package me.jadehypixel.annihilation.resource;

import me.jadehypixel.annihilation.classes.ClassEnvironment;

/** Opt-in class extension for resource-experience rules that can affect any recipient. */
public interface ResourceExperienceContributor {
    ResourceExperienceModifier createResourceExperienceModifier(ClassEnvironment environment);
}
