package dev.modding.legacyconnector.util;

import net.minecraft.world.level.block.Block;

/** Implemented on {@code BlockEntityType} by a mixin: lets the layer add a block the type accepts. */
public interface BlockEntityTypeExtras {
    void legacyconnector$addValidBlock(Block block);

    /** Whether the layer added this block; the mod's own list leaves it out. */
    boolean legacyconnector$addedBlock(Block block);
}
