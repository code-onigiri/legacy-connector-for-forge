package dev.modding.legacyconnector.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import dev.modding.legacyconnector.client.hud.HudLayout;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Where a legacy HUD handler draws (client HudLayout, which keeps legacy overlays apart): every fill, gradient, blit, string and item of the
 * screen's drawing ends in one of these methods. Only a flag test while no legacy HUD handler runs.
 */
@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsHudMeasureMixin {
    @Shadow
    @Final
    private PoseStack pose;

    @Inject(method = "fill(Lnet/minecraft/client/renderer/RenderType;IIIIII)V", at = @At("HEAD"), require = 0)
    private void legacyconnector$hudFill(RenderType type, int x1, int y1, int x2, int y2, int z, int color, CallbackInfo ci) {
        if (HudLayout.measuring) HudLayout.mark(pose.last().pose(), x1, y1, x2, y2);
    }

    @Inject(method = "fillGradient(Lcom/mojang/blaze3d/vertex/VertexConsumer;IIIIIII)V", at = @At("HEAD"), require = 0)
    private void legacyconnector$hudGradient(VertexConsumer consumer, int x1, int y1, int x2, int y2, int z, int from, int to, CallbackInfo ci) {
        if (HudLayout.measuring) HudLayout.mark(pose.last().pose(), x1, y1, x2, y2);
    }

    @Inject(method = "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFF)V", at = @At("HEAD"), require = 0)
    private void legacyconnector$hudBlit(ResourceLocation atlas, int x1, int x2, int y1, int y2, int z, float u0, float u1, float v0, float v1, CallbackInfo ci) {
        if (HudLayout.measuring) HudLayout.mark(pose.last().pose(), x1, y1, x2, y2);
    }

    @Inject(method = "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFFFFFF)V", at = @At("HEAD"), require = 0)
    private void legacyconnector$hudTintedBlit(ResourceLocation atlas, int x1, int x2, int y1, int y2, int z, float u0, float u1, float v0, float v1,
            float r, float g, float b, float a, CallbackInfo ci) {
        if (HudLayout.measuring) HudLayout.mark(pose.last().pose(), x1, y1, x2, y2);
    }

    @Inject(method = "drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I", at = @At("HEAD"), require = 0)
    private void legacyconnector$hudString(Font font, String text, int x, int y, int color, boolean shadow, CallbackInfoReturnable<Integer> cir) {
        if (HudLayout.measuring && text != null) HudLayout.mark(pose.last().pose(), x, y, x + font.width(text), y + font.lineHeight);
    }

    @Inject(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I", at = @At("HEAD"), require = 0)
    private void legacyconnector$hudText(Font font, FormattedCharSequence text, int x, int y, int color, boolean shadow, CallbackInfoReturnable<Integer> cir) {
        if (HudLayout.measuring && text != null) HudLayout.mark(pose.last().pose(), x, y, x + font.width(text), y + font.lineHeight);
    }

    @Inject(method = "renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;IIII)V",
            at = @At("HEAD"), require = 0)
    private void legacyconnector$hudItem(LivingEntity holder, Level level, ItemStack stack, int x, int y, int seed, int guiOffset, CallbackInfo ci) {
        if (HudLayout.measuring && !stack.isEmpty()) HudLayout.mark(pose.last().pose(), x, y, x + 16, y + 16);
    }
}
