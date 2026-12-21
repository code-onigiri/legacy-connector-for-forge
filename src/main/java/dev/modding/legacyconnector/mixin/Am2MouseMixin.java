package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import dev.modding.legacyconnector.v1_7_10.compat.am2.Am2Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MouseHandler.class)
public abstract class Am2MouseMixin {
    @WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void legacyconnector$orientAm2Mouse(LocalPlayer player, double yaw, double pitch, Operation<Void> original) {
        if (Am2Camera.reverseMouse(Minecraft.getInstance().player)) {
            yaw = -yaw;
            pitch = -pitch;
        }
        original.call(player, yaw, pitch);
    }
}
