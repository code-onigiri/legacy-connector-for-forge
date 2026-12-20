package dev.modding.legacyconnector.v1_12_2.adapter;

import legacyconnector.v1_12_2.net.minecraft.block.Block;

/** Host of a 1.12.2 track with tile entities: a modern rail and an entity block (see {@link Legacy1122EntityHost}). */
public class Legacy1122EntityRailBlock extends Legacy1122RailBlock implements Legacy1122EntityHost {
    public Legacy1122EntityRailBlock(Block legacy, Properties properties) {
        super(legacy, properties);
    }

    @Override
    public Legacy1122Block mcc$sibling(Block legacy, Properties properties) {
        return new Legacy1122EntityRailBlock(legacy, properties);
    }
}
