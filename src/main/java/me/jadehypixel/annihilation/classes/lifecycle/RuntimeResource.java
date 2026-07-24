package me.jadehypixel.annihilation.classes.lifecycle;

public interface RuntimeResource extends AutoCloseable {
    ResourceLifetime lifetime();

    boolean isClosed();

    @Override
    void close();
}
