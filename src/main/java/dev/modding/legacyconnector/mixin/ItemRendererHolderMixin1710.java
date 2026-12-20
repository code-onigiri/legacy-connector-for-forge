package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import dev.modding.legacyconnector.v1_7_10.client.HeldItemHolder;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Notes the living entity a held item is drawn for: 1.7.10 chose a held item's icon with the holder
 * ({@code Item.getIcon(stack, pass, player, usingItem, useRemaining)}: a mod bow's pulling icons with the arrow on them).
 */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererHolderMixin1710 {
    @WrapMethod(method = "renderStatic(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;III)V", require = 0)
    private void legacyconnector$holder(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack pose,
            MultiBufferSource buffers, Level level, int light, int overlay, int seed, Operation<Void> original) {
        LivingEntity previous = HeldItemHolder.enter(entity);
        try {
            original.call(entity, stack, context, leftHand, pose, buffers, level, light, overlay, seed);
        } finally {
            HeldItemHolder.exit(previous);
        }
    }
}
