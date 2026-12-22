package dev.modding.legacyconnector.mixin;

import dev.modding.legacyconnector.v1_7_10.bridge.CustomItemEntities1710;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A legacy EntityItem is backed by a vanilla drop, not a LegacyEntityHost. */
@Mixin(ItemEntity.class)
public abstract class LegacyItemEntity1710Mixin {
    @Unique private boolean legacyconnector$hurtingDrop;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void legacyconnector$tickDrop(CallbackInfo ci) {
        var drop = CustomItemEntities1710.customDrop((ItemEntity) (Object) this);
        if (drop != null && drop.mcc$tickDrop()) ci.cancel();
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void legacyconnector$hurtDrop(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (legacyconnector$hurtingDrop) return;
        var drop = CustomItemEntities1710.customDrop((ItemEntity) (Object) this);
        if (drop == null) return;
        legacyconnector$hurtingDrop = true;
        try {
            cir.setReturnValue(drop.attackEntityFrom(legacyconnector.v1_7_10.net.minecraft.util.DamageSource.mcc$wrap(source), amount));
        } finally {
            legacyconnector$hurtingDrop = false;
        }
    }

    @Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
    private void legacyconnector$saveDrop(CompoundTag tag, CallbackInfo ci) {
        CustomItemEntities1710.save((ItemEntity) (Object) this, tag);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
    private void legacyconnector$loadDrop(CompoundTag tag, CallbackInfo ci) {
        CustomItemEntities1710.load((ItemEntity) (Object) this, tag);
    }
}
