package legacyconnector.v1_12_2.mcjty.theoneprobe.apiimpl;

import legacyconnector.v1_12_2.mcjty.theoneprobe.api.IProbeHitEntityData;
import legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d;

public class ProbeHitEntityData implements IProbeHitEntityData {
    private final Vec3d hitVec;

    public ProbeHitEntityData(Vec3d hitVec) {
        this.hitVec = hitVec;
    }

    @Override
    public Vec3d getHitVec() {
        return hitVec;
    }
}
