package legacyconnector.v1_12_2.mcjty.theoneprobe;

import legacyconnector.v1_12_2.mcjty.theoneprobe.api.IProbeConfig;
import legacyconnector.v1_12_2.mcjty.theoneprobe.api.ProbeMode;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.entity.Entity;

public class Tools {
    /** TOP's rule for one config setting: shown always (NORMAL), only while the probe is in extended mode (EXTENDED), or never (NOT). */
    public static boolean show(ProbeMode mode, IProbeConfig.ConfigMode cfg) {
        if (cfg == IProbeConfig.ConfigMode.EXTENDED) return mode == ProbeMode.EXTENDED;
        return cfg == IProbeConfig.ConfigMode.NORMAL;
    }

    public static String getModName(Block block) {
        var name = block == null ? null : block.getRegistryName();
        return name == null ? "minecraft" : modName(name.getResourceDomain());
    }

    public static String getModName(Entity entity) {
        return "minecraft";
    }

    private static String modName(String id) {
        try {
            return net.minecraftforge.fml.ModList.get().getModContainerById(id).map(c -> c.getModInfo().getDisplayName()).orElse(id);
        } catch (RuntimeException | LinkageError e) {
            return id;
        }
    }
}
