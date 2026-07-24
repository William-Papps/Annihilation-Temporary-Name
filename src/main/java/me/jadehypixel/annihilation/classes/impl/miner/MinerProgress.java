package me.jadehypixel.annihilation.classes.impl.miner;

final class MinerProgress {
    private boolean firstOreMined;
    private long resourcesReceived;

    int recordOre(int received, int interval) {
        if (received < 0) {
            throw new IllegalArgumentException("received cannot be negative");
        }
        if (interval <= 0) {
            throw new IllegalArgumentException("interval must be positive");
        }
        int furnaces = firstOreMined ? 0 : 1;
        firstOreMined = true;
        long previous = resourcesReceived;
        resourcesReceived = Math.addExact(resourcesReceived, received);
        furnaces = Math.addExact(
                furnaces,
                Math.toIntExact(resourcesReceived / interval - previous / interval));
        return furnaces;
    }

    boolean firstOreMined() {
        return firstOreMined;
    }

    long resourcesReceived() {
        return resourcesReceived;
    }
}
