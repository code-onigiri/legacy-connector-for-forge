package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.Window;
import dev.modding.legacyconnector.v1_7_10.client.TestWindow;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * An unattended test client's window is created hidden ({@link TestWindow}): the GLFW_VISIBLE hint is cleared right before the
 * window is made, so it never appears on the developer's desktop, not even for the frames before the first client tick.
 * (FML's early loading window is created before any mixin applies; test runs turn it off in config/fml.toml, see build.gradle.)
 */
@Mixin(Window.class)
public abstract class WindowTestHiddenMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/fml/loading/ImmediateWindowHandler;setupMinecraftWindow(Ljava/util/function/IntSupplier;Ljava/util/function/IntSupplier;Ljava/util/function/Supplier;Ljava/util/function/LongSupplier;)J",
            remap = false), require = 0)
    private static long legacyconnector$hiddenInTests(IntSupplier width, IntSupplier height, Supplier<String> title, LongSupplier monitor,
            Operation<Long> original) {
        if (TestWindow.hidden()) GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        return original.call(width, height, title, monitor);
    }
}
