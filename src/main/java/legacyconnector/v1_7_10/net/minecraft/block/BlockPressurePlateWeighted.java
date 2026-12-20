package legacyconnector.v1_7_10.net.minecraft.block;

import legacyconnector.v1_7_10.net.minecraft.block.material.Material;

/**
 * A weighted pressure plate: its metadata is its power (0-15), the share of {@code field_150068_a} entities standing on it (15 for the
 * light gold plate, 150 for the heavy iron one).
 */
public class BlockPressurePlateWeighted extends BlockBasePressurePlate {
    private final int field_150068_a;

    public BlockPressurePlateWeighted(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
        this.field_150068_a = "minecraft:heavy_weighted_pressure_plate".equals(info.legacyName()) || "heavy_weighted_pressure_plate".equals(info.legacyName()) ? 150 : 15;
    }

    public BlockPressurePlateWeighted(String texture, Material material, int maxWeight) {
        super(texture, material);
        this.field_150068_a = maxWeight;
    }

    @Override
    protected int getPlateState(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z) {
        java.util.List<?> entities = world.getEntitiesWithinAABB(legacyconnector.v1_7_10.net.minecraft.entity.Entity.class, getSensitiveAABB(x, y, z));
        int count = Math.min(entities == null ? 0 : entities.size(), field_150068_a);
        if (count <= 0) return 0;
        return legacyconnector.v1_7_10.net.minecraft.util.MathHelper.ceiling_float_int((float) count / (float) field_150068_a * 15.0F);
    }

    @Override
    protected int getPowerFromMeta(int meta) {
        return meta;
    }

    @Override
    protected int getMetaFromPower(int power) {
        return power;
    }

    @Override
    public int tickRate(legacyconnector.v1_7_10.net.minecraft.world.World world) {
        return 10;
    }
}
