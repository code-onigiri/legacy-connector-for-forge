package legacyconnector.v1_12_2.mcjty.theoneprobe.api;

import legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d;

/** The One Probe 1.12.2 API (mcjty.theoneprobe.api): re-implemented in the shim; the probe info is shown through Jade. */
public interface IProbeHitEntityData {
    Vec3d getHitVec();
}
