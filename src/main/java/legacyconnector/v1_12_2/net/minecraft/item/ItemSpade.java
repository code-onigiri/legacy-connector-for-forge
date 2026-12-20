package legacyconnector.v1_12_2.net.minecraft.item;

import com.google.common.collect.Sets;

public class ItemSpade extends ItemTool {
    private static final java.util.Set<legacyconnector.v1_12_2.net.minecraft.block.Block> EFFECTIVE_ON = Sets.newHashSet();

    public ItemSpade(ToolMaterial material) {
        super(1.5F, -3.0F, material, EFFECTIVE_ON);
    }

    /** 1.12.2: a shovel harvests snow layers and snow blocks. */
    @Override
    public boolean canHarvestBlock(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
        var block = state == null ? null : state.getBlock();
        return block != null && (block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.SNOW_LAYER || block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.SNOW);
    }
}
