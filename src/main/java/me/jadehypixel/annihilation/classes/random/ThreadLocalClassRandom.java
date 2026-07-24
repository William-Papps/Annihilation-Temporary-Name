package me.jadehypixel.annihilation.classes.random;

import java.util.concurrent.ThreadLocalRandom;

public final class ThreadLocalClassRandom implements ClassRandom {
    @Override
    public double nextDouble() {
        return ThreadLocalRandom.current().nextDouble();
    }

    @Override
    public int nextInt(int bound) {
        return ThreadLocalRandom.current().nextInt(bound);
    }
}
