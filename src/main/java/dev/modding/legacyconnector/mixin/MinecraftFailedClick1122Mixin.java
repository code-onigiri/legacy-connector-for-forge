package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import dev.modding.legacyconnector.mixinplugin.ReportUnapplied;
import dev.modding.legacyconnector.v1_12_2.bridge.FailedClick1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A 1.12.2 item that answers a click on a block with FAIL still gets its {@code onItemRightClick} ({@link FailedClick1122}); not applied: a warning at the title screen. */
@ReportUnapplied
@Mixin(Minecraft.class)
public abstract class MinecraftFailedClick1122Mixin {
    @WrapOperation(method = "startUseItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItemOn(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"),
            require = 0)
    private InteractionResult legacyconnector$failGoesOn(MultiPlayerGameMode mode, LocalPlayer player, InteractionHand hand, BlockHitResult hit,
            Operation<InteractionResult> original) {
        FailedClick1122.begin();
        return FailedClick1122.forClick(original.call(mode, player, hand, hit));
    }
}
