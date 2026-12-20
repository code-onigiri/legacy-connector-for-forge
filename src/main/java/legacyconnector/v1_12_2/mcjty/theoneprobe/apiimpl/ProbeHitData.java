package legacyconnector.v1_12_2.mcjty.theoneprobe.apiimpl;

import legacyconnector.v1_12_2.mcjty.theoneprobe.api.IProbeHitData;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d;

public class ProbeHitData implements IProbeHitData {
    private final BlockPos pos;
    private final Vec3d hitVec;
    private final EnumFacing sideHit;
    private final ItemStack pickBlock;

    public ProbeHitData(BlockPos pos, Vec3d hitVec, EnumFacing sideHit, ItemStack pickBlock) {
        this.pos = pos;
        this.hitVec = hitVec;
        this.sideHit = sideHit;
        this.pickBlock = pickBlock;
    }

    @Override
    public BlockPos getPos() {
        return pos;
    }

    @Override
    public Vec3d getHitVec() {
        return hitVec;
    }

    @Override
    public EnumFacing getSideHit() {
        return sideHit;
    }

    @Override
    public ItemStack getPickBlock() {
        return pickBlock;
    }
}
