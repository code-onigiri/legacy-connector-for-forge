package legacyconnector.v1_12_2.mcjty.theoneprobe.apiimpl.providers;

import legacyconnector.v1_12_2.mcjty.theoneprobe.api.IProbeHitData;
import legacyconnector.v1_12_2.mcjty.theoneprobe.api.IProbeInfo;
import legacyconnector.v1_12_2.mcjty.theoneprobe.api.IProbeInfoProvider;
import legacyconnector.v1_12_2.mcjty.theoneprobe.api.ProbeMode;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.world.World;

/**
 * TOP's own block provider (name, harvest level, chest contents, crops, ...). Jade shows those itself, so this adds nothing; mods that
 * delegate to it ({@code new DefaultProbeInfoProvider().addProbeInfo(...)}) link and get no extra lines.
 */
public class DefaultProbeInfoProvider implements IProbeInfoProvider {
    @Override
    public String getID() {
        return "theoneprobe:default";
    }

    @Override
    public void addProbeInfo(ProbeMode mode, IProbeInfo probeInfo, EntityPlayer player, World world, IBlockState blockState, IProbeHitData data) {
    }
}
