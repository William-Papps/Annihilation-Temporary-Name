package me.jadehypixel.annihilation.config;

/** Defines when a validated configuration change can take effect safely. */
public enum ReloadCategory {
    LIVE,
    NEXT_APPLICATION,
    NEXT_MATCH,
    RESTART
}
