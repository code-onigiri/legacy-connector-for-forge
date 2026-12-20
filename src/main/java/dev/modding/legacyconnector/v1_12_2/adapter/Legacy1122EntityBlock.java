package dev.modding.legacyconnector.v1_12_2.adapter;

import legacyconnector.v1_12_2.net.minecraft.block.Block;

/** A 1.12.2 block that has a tile entity (see {@link Legacy1122EntityHost}). */
public class Legacy1122EntityBlock extends Legacy1122PlainBlock implements Legacy1122EntityHost {
    public Legacy1122EntityBlock(Block legacy, Properties properties) {
        super(legacy, properties);
    }

    @Override
    public Legacy1122Block mcc$sibling(Block legacy, Properties properties) {
        return new Legacy1122EntityBlock(legacy, properties);
    }
}
