package dev.modding.legacyconnector.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.resources.ResourceLocation;

/**
 * Placeholder JEI plugin for legacy inventory layout adjustments (b1.7.3 layer is omitted in the 1.20.1 Forge port).
 */
@JeiPlugin
public final class LegacyInventoryJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation("legacyconnector", "inventory_layout");
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
    }
}
