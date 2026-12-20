package dev.modding.legacyconnector.core.worldgen;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Modern constructors that are safe to call from a generation thread. A level's own random ({@code Level.random}, a
 * {@code LegacyRandomSource}) throws "Accessing LegacyRandomSource from multiple threads" when a generation thread and the server thread
 * draw from it at the same moment, and some vanilla constructors draw from it: legacy code builds item entities while it generates
 * (a generator breaking a block drops its item), so those go through here.
 */
public final class GenerationSafe {
    private GenerationSafe() {}

    /**
     * {@code new ItemEntity(level, x, y, z, stack)} without the level's random: the same initial motion (x and z uniform in
     * [-0.1, 0.1), y 0.2) drawn from the calling thread's own random.
     */
    public static ItemEntity itemEntity(Level level, double x, double y, double z, ItemStack stack) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return new ItemEntity(level, x, y, z, stack, initialMotion(r.nextDouble()), 0.2D, initialMotion(r.nextDouble()));
    }

    /** The horizontal start motion of a dropped item from a uniform draw in [0, 1), as the modern constructor computes it. */
    static double initialMotion(double uniform) {
        return uniform * 0.2D - 0.1D;
    }
}
