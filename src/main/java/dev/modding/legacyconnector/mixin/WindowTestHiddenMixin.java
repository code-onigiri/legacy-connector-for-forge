package dev.modding.legacyconnector.mixin;

import com.mojang.blaze3d.platform.Window;
import dev.modding.legacyconnector.v1_7_10.client.TestWindow;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An unattended test client's window is created hidden ({@link TestWindow}): the GLFW_VISIBLE hint is cleared right before the
 * window is made, so it never appears on the developer's desktop, not even for the frames before the first client tick.
 * (FML's early loading window is created before any mixin applies; test runs turn it off in config/fml.toml, see build.gradle.)
 */
@Mixin(Window.class)
public abstract class WindowTestHiddenMixin {
    @Inject(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/fml/loading/ImmediateWindowHandler;setupMinecraftWindow(Ljava/util/function/IntSupplier;Ljava/util/function/IntSupplier;Ljava/util/function/Supplier;Ljava/util/function/LongSupplier;)J",
            remap = false), require = 0)
    private void legacyconnector$hiddenInTests(CallbackInfo ci) {
        if (TestWindow.hidden()) GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
    }
}
