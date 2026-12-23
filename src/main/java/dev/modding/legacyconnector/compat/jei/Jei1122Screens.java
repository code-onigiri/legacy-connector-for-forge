package dev.modding.legacyconnector.compat.jei;

import java.util.List;
import java.util.Optional;
import dev.modding.legacyconnector.v1_12_2.bridge.FluidBridge1122;
import dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122;
import mezz.jei.api.constants.VanillaTypes;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraftforge.fluids.FluidStack;

/** JEI 4's bookmark action forwarded from legacy screens. */
final class Jei1122Screens {
    private static Object bookmarking;

    private Jei1122Screens() {}

    static boolean bookmark(Object legacy) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        Screen screen = mc.screen;
        if (legacy == null || screen == null || !mc.isSameThread()) return false;
        net.minecraft.client.KeyMapping key = null;
        for (var k : mc.options.keyMappings) if ("key.jei.bookmark".equals(k.getName())) key = k;
        if (key == null || key.isUnbound() || key.getKey().getType() == com.mojang.blaze3d.platform.InputConstants.Type.MOUSE) return false;
        int keyCode = key.getKey().getType() == com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM ? key.getKey().getValue() : -1;
        int scanCode = key.getKey().getType() == com.mojang.blaze3d.platform.InputConstants.Type.SCANCODE ? key.getKey().getValue() : 0;
        int modifiers = switch (key.getKeyModifier()) {
            case CONTROL -> org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL;
            case SHIFT -> org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT;
            case ALT -> org.lwjgl.glfw.GLFW.GLFW_MOD_ALT;
            default -> 0;
        };
        Object before = bookmarking;
        bookmarking = legacy;
        try {
            var event = new net.minecraftforge.client.event.ScreenEvent.KeyPressed.Pre(screen, keyCode, scanCode, modifiers);
            return net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(event);
        } finally {
            bookmarking = before;
        }
    }

    static void register(mezz.jei.api.registration.IGuiHandlerRegistration registration,
            List<legacyconnector.v1_12_2.mezz.jei.api.gui.IGlobalGuiHandler> legacyHandlers) {
        registration.addGlobalGuiHandler(new mezz.jei.api.gui.handlers.IGlobalGuiHandler() {
            @Override
            public java.util.Collection<Rect2i> getGuiExtraAreas() {
                java.util.List<Rect2i> out = new java.util.ArrayList<>();
                for (var handler : legacyHandlers) {
                    try {
                        var areas = handler.getGuiExtraAreas();
                        if (areas != null) for (var area : areas) if (area != null) out.add(new Rect2i(area.x, area.y, area.width, area.height));
                    } catch (RuntimeException | LinkageError ignored) {
                    }
                }
                return out;
            }

            @Override
            public Optional<mezz.jei.api.runtime.IClickableIngredient<?>> getClickableIngredientUnderMouse(double x, double y) {
                Object ingredient = bookmarking;
                if (ingredient == null) for (var handler : legacyHandlers) {
                    try {
                        ingredient = handler.getIngredientUnderMouse((int) x, (int) y);
                    } catch (RuntimeException | LinkageError ignored) {
                    }
                    if (ingredient != null) break;
                }
                var runtime = Jei1122Bridge.runtime();
                if (ingredient == null || runtime == null) return Optional.empty();
                Rect2i area = new Rect2i((int) x, (int) y, 1, 1);
                if (ingredient instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack && !stack.isEmpty())
                    return (Optional) runtime.getIngredientManager().createClickableIngredient(VanillaTypes.ITEM_STACK, Stacks1122.toModern(stack), area, false);
                if (ingredient instanceof legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack stack) {
                    FluidStack modern = FluidBridge1122.toModern(stack);
                    if (modern != null && !modern.isEmpty()) return (Optional) runtime.getIngredientManager().createClickableIngredient(mezz.jei.api.forge.ForgeTypes.FLUID_STACK, modern, area, false);
                }
                return Optional.empty();
            }
        });
    }
}
