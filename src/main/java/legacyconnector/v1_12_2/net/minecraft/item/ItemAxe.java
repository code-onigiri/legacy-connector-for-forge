package legacyconnector.v1_12_2.net.minecraft.item;

import com.google.common.collect.Sets;

public class ItemAxe extends ItemTool {
    private static final java.util.Set<legacyconnector.v1_12_2.net.minecraft.block.Block> EFFECTIVE_ON = Sets.newHashSet();

    /** 1.12.2's axe damage and speed per vanilla material (wood, stone, iron, diamond, gold). */
    private static final float[] ATTACK_DAMAGES = {6.0F, 8.0F, 8.0F, 8.0F, 6.0F};
    private static final float[] ATTACK_SPEEDS = {-3.2F, -3.2F, -3.1F, -3.0F, -3.0F};

    public ItemAxe(ToolMaterial material) {
        super(6.0F, -3.2F, material, EFFECTIVE_ON);
        // 1.12.2 took both from its tables by the material's ordinal (a material a mod added has none there: the plain formula, not 1.12.2's crash)
        int o = material == null ? -1 : material.ordinal();
        if (o >= 0 && o < ATTACK_DAMAGES.length) {
            this.attackDamage = ATTACK_DAMAGES[o];
            this.attackSpeed = ATTACK_SPEEDS[o];
        }
    }

    protected ItemAxe(ToolMaterial material, float damage, float speed) {
        super(damage, speed, material, EFFECTIVE_ON);
    }

    /** 1.12: every block of wood, plant or vine material is mined at the tool material's speed, whatever tool the block names. */
    @Override
    public float getDestroySpeed(ItemStack stack, legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
        var material = state == null ? null : state.getMaterial();
        if (material != null && (material == legacyconnector.v1_12_2.net.minecraft.block.material.Material.WOOD || material == legacyconnector.v1_12_2.net.minecraft.block.material.Material.PLANTS || material == legacyconnector.v1_12_2.net.minecraft.block.material.Material.VINE)) return efficiency;
        return super.getDestroySpeed(stack, state);
    }
}
