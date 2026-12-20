package dev.modding.legacyconnector.v1_12_2.compat.fluidlogged;

import legacyconnector.v1_12_2.net.minecraft.block.Block;
import dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122Block;
import dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122EntityHost;

/** {@link FluidloggableBlock1122} for a block with a tile entity (see {@link Legacy1122EntityHost}). */
public class FluidloggableEntityBlock1122 extends FluidloggableBlock1122 implements Legacy1122EntityHost {
    public FluidloggableEntityBlock1122(Block legacy, Properties properties) {
        super(legacy, properties);
    }

    @Override
    public Legacy1122Block mcc$sibling(Block legacy, Properties properties) {
        return new FluidloggableEntityBlock1122(legacy, properties);
    }
}
