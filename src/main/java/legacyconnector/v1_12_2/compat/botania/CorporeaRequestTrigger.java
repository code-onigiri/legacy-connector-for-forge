package legacyconnector.v1_12_2.compat.botania;

import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.WorldServer;

/** An advancement trigger of 1.12.2: the hosted version has achievements of its own, which its own code grants. */
public final class CorporeaRequestTrigger {
    public static final CorporeaRequestTrigger INSTANCE = new CorporeaRequestTrigger();

    public void trigger(EntityPlayerMP player, WorldServer world, BlockPos pos, int count) {
    }
}
