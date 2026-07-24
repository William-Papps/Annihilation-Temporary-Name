package me.jadehypixel.annihilation.classes.impl.miner;

record MinerYield(int primaryAmount, int bonusCoal) {
    MinerYield {
        if (primaryAmount < 1) {
            throw new IllegalArgumentException("primaryAmount must be positive");
        }
        if (bonusCoal < 0) {
            throw new IllegalArgumentException("bonusCoal cannot be negative");
        }
    }
}
