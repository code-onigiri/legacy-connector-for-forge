package legacyconnector.v1_12_2.mezz.jei.plugins.vanilla.ingredients.fluid;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.client.Minecraft;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack;

/**
 * JEI 4's fluid renderer, which categories pass to their fluid slots. In a recipe slot the modern JEI draws the fluid itself, at this
 * renderer's capacity and size ({@code Jei1122Bridge}); drawn by a mod directly, it fills the area from the bottom with the fluid's sprite.
 */
public class FluidStackRenderer implements legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientRenderer<FluidStack> {
    public enum TooltipMode {
        SHOW_AMOUNT, SHOW_AMOUNT_AND_CAPACITY, ITEM_LIST
    }

    private final int capacityMb;
    private final TooltipMode tooltipMode;
    private final int width;
    private final int height;
    private final legacyconnector.v1_12_2.mezz.jei.api.gui.IDrawable overlay;

    public FluidStackRenderer() {
        this(1000, TooltipMode.ITEM_LIST, 16, 16, null);
    }

    public FluidStackRenderer(int capacityMb, boolean showCapacity, int width, int height, legacyconnector.v1_12_2.mezz.jei.api.gui.IDrawable overlay) {
        this(capacityMb, showCapacity ? TooltipMode.SHOW_AMOUNT_AND_CAPACITY : TooltipMode.SHOW_AMOUNT, width, height, overlay);
    }

    public FluidStackRenderer(int capacityMb, TooltipMode tooltipMode, int width, int height, legacyconnector.v1_12_2.mezz.jei.api.gui.IDrawable overlay) {
        this.capacityMb = capacityMb;
        this.tooltipMode = tooltipMode;
        this.width = width;
        this.height = height;
        this.overlay = overlay;
    }

    public int mcc$capacity() {
        return capacityMb;
    }

    public boolean mcc$showCapacity() {
        return tooltipMode == TooltipMode.SHOW_AMOUNT_AND_CAPACITY;
    }

    @Override
    public void render(Minecraft minecraft, int xPosition, int yPosition, FluidStack fluidStack) {
        dev.modding.legacyconnector.compat.jei.Jei1122Renderers.fluid(xPosition, yPosition, width, height, capacityMb, fluidStack);
        if (overlay != null) overlay.draw(minecraft, xPosition, yPosition);
    }

    @Override
    public List<String> getTooltip(Minecraft minecraft, FluidStack fluidStack, legacyconnector.v1_12_2.net.minecraft.client.util.ITooltipFlag tooltipFlag) {
        List<String> tooltip = new ArrayList<>();
        if (fluidStack == null) return tooltip;
        tooltip.add(fluidStack.getLocalizedName());
        if (tooltipMode == TooltipMode.SHOW_AMOUNT_AND_CAPACITY) tooltip.add(fluidStack.amount + " / " + capacityMb + " mB");
        else if (tooltipMode == TooltipMode.SHOW_AMOUNT) tooltip.add(fluidStack.amount + " mB");
        return tooltip;
    }
}
