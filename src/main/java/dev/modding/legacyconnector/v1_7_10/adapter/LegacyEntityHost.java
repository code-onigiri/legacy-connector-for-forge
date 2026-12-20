package dev.modding.legacyconnector.v1_7_10.adapter;

import net.minecraft.world.level.block.EntityBlock;

/** A host of a legacy block with tile entities, plain ({@link LegacyEntityBlockAdapter}) or a track ({@link LegacyEntityRailBlockAdapter}). */
public interface LegacyEntityHost extends LegacyBlockAdapter, EntityBlock {
}
