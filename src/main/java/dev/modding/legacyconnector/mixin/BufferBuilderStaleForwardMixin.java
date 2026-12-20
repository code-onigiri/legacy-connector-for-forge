package dev.modding.legacyconnector.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.modding.legacyconnector.core.client.StaleBuilders;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A write to a builder the buffer source ended goes to the builder that followed it ({@link StaleBuilders}); a building builder is untouched. */
@Mixin(BufferBuilder.class)
public abstract class BufferBuilderStaleForwardMixin implements StaleBuilders.Link {
    @Shadow
    private boolean building;

    @Unique
    private BufferBuilder legacyconnector$next;

    @Override
    public Object legacyconnector$successor() {
        return legacyconnector$next;
    }

    @Override
    public void legacyconnector$setSuccessor(Object next) {
        legacyconnector$next = next instanceof BufferBuilder b ? b : null;
    }

    @Unique
    private BufferBuilder legacyconnector$live() {
        if (building) return null;
        return StaleBuilders.live((BufferBuilder) (Object) this, b -> (BufferBuilder) ((StaleBuilders.Link) b).legacyconnector$successor(),
                b -> ((BufferBuilderStaleForwardMixin) (Object) b).building);
    }

    @Inject(method = "vertex(DDD)Lcom/mojang/blaze3d/vertex/VertexConsumer;", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$addVertex(double x, double y, double z, CallbackInfoReturnable<VertexConsumer> cir) {
        BufferBuilder live = legacyconnector$live();
        if (live != null) cir.setReturnValue(live.vertex(x, y, z));
    }

    @Inject(method = "color(IIII)Lcom/mojang/blaze3d/vertex/VertexConsumer;", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$setColor(int r, int g, int b, int a, CallbackInfoReturnable<VertexConsumer> cir) {
        BufferBuilder live = legacyconnector$live();
        if (live != null) cir.setReturnValue(live.color(r, g, b, a));
    }

    @Inject(method = "uv(FF)Lcom/mojang/blaze3d/vertex/VertexConsumer;", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$setUv(float u, float v, CallbackInfoReturnable<VertexConsumer> cir) {
        BufferBuilder live = legacyconnector$live();
        if (live != null) cir.setReturnValue(live.uv(u, v));
    }

    @Inject(method = "overlayCoords(II)Lcom/mojang/blaze3d/vertex/VertexConsumer;", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$setUv1(int u, int v, CallbackInfoReturnable<VertexConsumer> cir) {
        BufferBuilder live = legacyconnector$live();
        if (live != null) cir.setReturnValue(live.overlayCoords(u, v));
    }

    @Inject(method = "uv2(II)Lcom/mojang/blaze3d/vertex/VertexConsumer;", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$setUv2(int u, int v, CallbackInfoReturnable<VertexConsumer> cir) {
        BufferBuilder live = legacyconnector$live();
        if (live != null) cir.setReturnValue(live.uv2(u, v));
    }

    @Inject(method = "normal(FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$setNormal(float x, float y, float z, CallbackInfoReturnable<VertexConsumer> cir) {
        BufferBuilder live = legacyconnector$live();
        if (live != null) cir.setReturnValue(live.normal(x, y, z));
    }

    @Inject(method = "endVertex()V", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$endVertex(CallbackInfo ci) {
        BufferBuilder live = legacyconnector$live();
        if (live != null) {
            live.endVertex();
            ci.cancel();
        }
    }

    @Inject(method = "vertex(FFFFFFFFFIIFFF)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$addFullVertex(float x, float y, float z, float r, float g, float b, float a, float u, float v, int overlay, int light,
            float nx, float ny, float nz, CallbackInfo ci) {
        BufferBuilder live = legacyconnector$live();
        if (live != null) {
            live.vertex(x, y, z, r, g, b, a, u, v, overlay, light, nx, ny, nz);
            ci.cancel();
        }
    }
}
