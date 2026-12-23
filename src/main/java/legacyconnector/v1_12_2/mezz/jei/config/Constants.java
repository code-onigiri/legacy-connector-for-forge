package legacyconnector.v1_12_2.mezz.jei.config;

import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/**
 * JEI 4's constants plugins read. {@link #RECIPE_GUI_VANILLA}, the sheet of JEI 4's vanilla recipe pieces (furnace flame, arrow), is the
 * layer's own drawing of those pieces at the same places of the sheet (the modern JEI has no such sheet).
 */
public final class Constants {
    public static final String RESOURCE_DOMAIN = "jei";
    public static final String TEXTURE_GUI_PATH = "textures/gui/";
    public static final String TEXTURE_GUI_VANILLA = "legacyconnector:textures/gui/jei4_gui_vanilla.png";
    public static final ResourceLocation RECIPE_GUI_VANILLA = new ResourceLocation("legacyconnector", "textures/gui/jei4_gui_vanilla.png");
    public static final int MAX_TOOLTIP_WIDTH = 125;
    public static final String UNIVERSAL_RECIPE_TRANSFER_UID = "universal recipe transfer handler";

    private Constants() {
    }
}
