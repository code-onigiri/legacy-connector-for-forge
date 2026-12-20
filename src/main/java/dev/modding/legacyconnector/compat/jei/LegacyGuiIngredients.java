package dev.modding.legacyconnector.compat.jei;

import java.util.Optional;
import legacyconnector.v1_7_10.net.minecraft.client.gui.inventory.GuiContainer;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.renderer.Rect2i;
import dev.modding.legacyconnector.compat.cofh.CofhGuiTanks;

/**
 * What a legacy screen shows under the mouse besides its slots, as an ingredient JEI can look up (R and U, click): an item an NEI object handler
 * names for that spot, and the fluid of a gauge the GUI draws. Slots are JEI's own business.
 */
final class LegacyGuiIngredients {
    private LegacyGuiIngredients() {}

    static Optional<IClickableIngredient<?>> under(IJeiRuntime runtime, GuiContainer legacy, int guiLeft, int guiTop, double mouseX, double mouseY) {
        if (runtime == null || legacy == null) return Optional.empty();
        var ingredients = runtime.getIngredientManager();
        int mx = (int) Math.floor(mouseX), my = (int) Math.floor(mouseY);
        try {
            for (var gauge : CofhGuiTanks.gauges(legacy)) {
                Rect2i area = new Rect2i(guiLeft + gauge.x(), guiTop + gauge.y(), gauge.width(), gauge.height());
                if (!area.contains(mx, my)) continue;
                var built = ingredients.createClickableIngredient(ForgeTypes.FLUID_STACK, gauge.fluid(), area, true);
                if (built.isPresent()) return Optional.of(built.get());
            }
            for (var handler : legacyconnector.v1_7_10.codechicken.nei.forge.GuiContainerManager.objectHandlers) {
                legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack = handler.getStackUnderMouse(legacy, mx - guiLeft, my - guiTop);
                if (stack == null) continue;
                var modern = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$toModern(stack);
                if (modern.isEmpty()) continue;
                var built = ingredients.createClickableIngredient(modern, new Rect2i(mx - 8, my - 8, 16, 16), true);
                if (built.isPresent()) return Optional.of(built.get());
            }
        } catch (RuntimeException | LinkageError e) {
            // a handler that fails answers nothing
        }
        return Optional.empty();
    }
}
