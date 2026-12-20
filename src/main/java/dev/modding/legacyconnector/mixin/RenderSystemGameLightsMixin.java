package dev.modding.legacyconnector.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Vector3f;
import dev.modding.legacyconnector.core.glsl.GameLights;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The game sets its two diffuse lights up ({@code setShaderLights}: level, item and GUI lighting), where 1.16 set {@code GL_LIGHT0/1} up again: the
 * light colours and directions a legacy mod set with {@code glLight} since are the game's again ({@link GameLights}). Nothing changes for the game's
 * own draws, whose shaders never read them.
 */
@Mixin(RenderSystem.class)
public abstract class RenderSystemGameLightsMixin {
    @Inject(method = "setShaderLights", at = @At("TAIL"), require = 0)
    private static void legacyconnector$gameLights(Vector3f light0, Vector3f light1, CallbackInfo ci) {
        GameLights.reset();
    }
}
