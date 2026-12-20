package legacyconnector.v1_12_2.net.minecraft.item;

import com.google.common.collect.Sets;

public class ItemPickaxe extends ItemTool {
    private static final java.util.Set<legacyconnector.v1_12_2.net.minecraft.block.Block> EFFECTIVE_ON = Sets.newHashSet();

    public ItemPickaxe(ToolMaterial material) {
        super(1.0F, -2.8F, material, EFFECTIVE_ON);
    }

    /** Vanilla: a pickaxe harvests the blocks it mines when its material's level reaches the block's (stone 1, iron 2, diamond 3). */
    @Override
    public boolean canHarvestBlock(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
        try {
            if (state == null) return false;
            int level = toolMaterial == null ? 0 : toolMaterial.getHarvestLevel();
            var block = state.getBlock();
            // a block 1.12.2 never had (a modern one standing in): the modern mineable tag and tier
            if (mcc$modernOnly(block)) return mcc$effective("pickaxe", state) && level >= mcc$requiredLevel(state);
            // 1.12.2: obsidian needs diamond; diamond, emerald, gold and redstone need iron; iron and lapis need stone
            if (block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.OBSIDIAN) return level == 3;
            if (block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.DIAMOND_BLOCK || block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.DIAMOND_ORE || block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.EMERALD_ORE || block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.EMERALD_BLOCK
                    || block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.GOLD_BLOCK || block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.GOLD_ORE || block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.REDSTONE_ORE || block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.LIT_REDSTONE_ORE) return level >= 2;
            if (block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.IRON_BLOCK || block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.IRON_ORE || block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.LAPIS_BLOCK || block == legacyconnector.v1_12_2.net.minecraft.init.Blocks.LAPIS_ORE) return level >= 1;
            var m = state.getMaterial();
            return m == legacyconnector.v1_12_2.net.minecraft.block.material.Material.ROCK || m == legacyconnector.v1_12_2.net.minecraft.block.material.Material.IRON || m == legacyconnector.v1_12_2.net.minecraft.block.material.Material.ANVIL;
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** A modern block with no 1.12.2 original (not in the vanilla table, not a legacy mod's block): its tags answer, not 1.12's rules. */
    static boolean mcc$modernOnly(legacyconnector.v1_12_2.net.minecraft.block.Block block) {
        return block != null && block.mcc$vanilla == null && block.mcc$modern instanceof net.minecraft.world.level.block.Block
                && !(block.mcc$modern instanceof dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122Block);
    }

    /** 1.12: every block of rock, iron or anvil material is mined at the tool material's speed, whatever tool the block names. */
    @Override
    public float getDestroySpeed(ItemStack stack, legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
        var material = state == null ? null : state.getMaterial();
        if (material != null && (material == legacyconnector.v1_12_2.net.minecraft.block.material.Material.IRON || material == legacyconnector.v1_12_2.net.minecraft.block.material.Material.ANVIL || material == legacyconnector.v1_12_2.net.minecraft.block.material.Material.ROCK)) return efficiency;
        return super.getDestroySpeed(stack, state);
    }
}
