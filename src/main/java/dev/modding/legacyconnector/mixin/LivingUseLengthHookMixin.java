package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesFood;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesFood.USE_LENGTH}): 1.7.10's EntityPlayer.getItemInUseDuration counted the ticks in use from the item's
 * use length, which a coremod replaced by a hook given the length the use started with (eating that takes longer or shorter). 1.21.1's
 * getTicksUsingItem counts from the item's length the same way; the length the use started with is what startUsingItem left (after NeoForge's event).
 */
@CoremodHook
@Mixin(LivingEntity.class)
public abstract class LivingUseLengthHookMixin {
    @Unique
    private int legacyconnector$useStarted;

    @Shadow
    public abstract boolean isUsingItem();

    @Shadow
    public abstract int getUseItemRemainingTicks();

    @Inject(method = "startUsingItem", at = @At("TAIL"), require = 0)
    private void legacyconnector$coremodUseStarted(InteractionHand hand, CallbackInfo ci) {
        if (CoremodSitesFood.USE_LENGTH.listed()) legacyconnector$useStarted = isUsingItem() ? getUseItemRemainingTicks() : 0;
    }

    @WrapOperation(method = "getTicksUsingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getUseDuration(Lnet/minecraft/world/entity/LivingEntity;)I"),
            require = 0)
    private int legacyconnector$coremodUseLength(ItemStack stack, LivingEntity entity, Operation<Integer> original) {
        int length = original.call(stack, entity);
        if (!CoremodSitesFood.USE_LENGTH.listed() || !((Object) this instanceof Player player)) return length;
        return CoremodSitesFood.useLength(player, legacyconnector$useStarted, length);
    }
}
