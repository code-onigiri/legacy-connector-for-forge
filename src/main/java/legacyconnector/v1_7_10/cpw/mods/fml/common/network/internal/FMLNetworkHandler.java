package legacyconnector.v1_7_10.cpw.mods.fml.common.network.internal;

import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/** FML's network entry points that mods call directly (GUI opening). */
public class FMLNetworkHandler {
    public static void openGui(EntityPlayer entityPlayer, Object mod, int modGuiId, World world, int x, int y, int z) {
        if (entityPlayer != null) entityPlayer.openGui(mod, modGuiId, world, x, y, z);
    }

    /** The packet that spawns a mod entity on a client (Factorization sends it again when its spawn data changed); null for an entity no mod registered, as in FML. */
    public static legacyconnector.v1_7_10.net.minecraft.network.Packet getEntitySpawningPacket(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity) {
        if (legacyconnector.v1_7_10.cpw.mods.fml.common.registry.EntityRegistry.instance().lookupModSpawn(entity.getClass(), false) == null) return null;
        return new SpawnPacket(entity);
    }

    private static final class SpawnPacket extends legacyconnector.v1_7_10.net.minecraft.network.Packet {
        private final legacyconnector.v1_7_10.net.minecraft.entity.Entity entity;

        SpawnPacket(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity) {
            this.entity = entity;
        }

        @Override
        public void mcc$send(net.minecraft.server.level.ServerPlayer player) {
            var packet = dev.modding.legacyconnector.core.network.SpawnAgain.packet(entity.mcc$entity, player);
            if (packet != null) player.connection.send(packet);
        }
    }
}
