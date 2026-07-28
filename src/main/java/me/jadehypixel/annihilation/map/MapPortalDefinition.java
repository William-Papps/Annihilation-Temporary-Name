package me.jadehypixel.annihilation.map;

import java.util.Objects;

/** Block-aligned activation pad and the material used while its destination is available. */
public record MapPortalDefinition(
        MapRegion region,
        String activeBlock
) {
    public MapPortalDefinition {
        Objects.requireNonNull(region, "region");
        activeBlock = Objects.requireNonNull(activeBlock, "activeBlock").trim();
        if (!activeBlock.matches("[a-z0-9._-]+:[a-z0-9._/-]+")) {
            throw new IllegalArgumentException("Invalid portal active block: " + activeBlock);
        }
    }
}
