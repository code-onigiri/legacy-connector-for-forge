package dev.modding.legacyconnector.mixin;

import it.unimi.dsi.fastutil.ints.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import dev.modding.legacyconnector.core.client.LateProjectileRemoval;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** A legacy projectile the server removed keeps one tick on the client for its own impact, see {@link LateProjectileRemoval}. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerLateRemovalMixin {
    @ModifyArg(method = "handleRemoveEntities", at = @At(value = "INVOKE",
            target = "Lit/unimi/dsi/fastutil/ints/IntList;forEach(Lit/unimi/dsi/fastutil/ints/IntConsumer;)V", remap = false), require = 0)
    private IntConsumer legacyconnector$holdLegacyProjectiles(IntConsumer remove) {
        return LateProjectileRemoval.filter(Minecraft.getInstance().level, remove);
    }
}
