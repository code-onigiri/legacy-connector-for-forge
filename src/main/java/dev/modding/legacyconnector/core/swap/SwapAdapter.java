package dev.modding.legacyconnector.core.swap;

import net.minecraft.world.entity.Entity;

/** One legacy version's side of the class swap: the legacy view of a player (or another entity) and the calls of its slots (typed against that version's shim). */
public interface SwapAdapter {
    /** The mod class the player's legacy view is an instance of when the class swap applies to this kind of player, else null. */
    Class<?> swappedClass(Entity entity);

    /** Whether the mod class overrides the method of the slot (declared outside the shim). */
    boolean overrides(Class<?> swapped, SwapSlot slot);

    /** Runs the legacy method of the slot on the player's view with the modern arguments of the call point; returns its result (boxed) or {@link PlayerSwapRuntime#VOID}. */
    Object invoke(Entity entity, SwapSlot slot, Object a, Object b, Object c);
}
