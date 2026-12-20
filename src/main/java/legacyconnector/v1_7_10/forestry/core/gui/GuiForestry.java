// Forestry 4.x internal class that add-ons (Magic Bees) extend or call; re-implemented for the Forestry bridge (compat/forestry).
package legacyconnector.v1_7_10.forestry.core.gui;

import legacyconnector.v1_7_10.net.minecraft.client.gui.inventory.GuiContainer;
import legacyconnector.v1_7_10.net.minecraft.inventory.Container;
import legacyconnector.v1_7_10.net.minecraft.inventory.IInventory;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;

/** Forestry 4's base GUI: a container screen drawing one background texture (no ledgers or widgets: those were Forestry's own). */
public abstract class GuiForestry<C extends Container, I extends IInventory> extends GuiContainer {
    protected final I inventory;
    protected final C container;
    public final ResourceLocation textureFile;

    protected GuiForestry(String texture, C container, I inventory) {
        this(new ResourceLocation("forestry", texture), container, inventory);
    }

    protected GuiForestry(ResourceLocation texture, C container, I inventory) {
        super(container);
        this.textureFile = texture;
        this.container = container;
        this.inventory = inventory;
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        bindTexture(textureFile);
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ySize);
    }

    protected void bindTexture(ResourceLocation texture) {
        mc.getTextureManager().bindTexture(texture);
    }

    public int getSizeX() {
        return xSize;
    }

    public int getSizeY() {
        return ySize;
    }

    public int getGuiLeft() {
        return guiLeft;
    }

    public int getGuiTop() {
        return guiTop;
    }
}
