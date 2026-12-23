package dev.modding.legacyconnector.v1_7_10.client;

import net.minecraft.resources.ResourceLocation;

/**
 * The vanilla GUI sheets 1.20.2 split into sprites ({@code icons.png}, {@code widgets.png}, {@code toasts.png}, {@code bars.png}, the creative screen's
 * {@code tabs.png} and {@code container/bundle.png}): composed from the corresponding vanilla sprites under the old name when needed, whatever the version
 * of the mod and however it built the location (an in-place mod's own {@code new ResourceLocation("minecraft", ...)}: a storage terminal's scroll bar
 * drew the missing texture).
 */
public final class LegacyGuiSheets {
    private static final String PREFIX = "textures/gui/";

    private LegacyGuiSheets() {}

    /** Called for every texture lookup on the render thread: cheap for any other location. */
    public static void ensure(ResourceLocation location) {
        if (location == null || !"minecraft".equals(location.getNamespace()) || !location.getPath().startsWith(PREFIX)) return;
        if (location.equals(LegacyCreativeTabs.LOCATION)) LegacyCreativeTabs.ensure();
        else if (location.equals(LegacyIcons.LOCATION)) LegacyIcons.ensure();
        else if (location.equals(LegacyWidgets.LOCATION)) LegacyWidgets.ensure();
        else if (location.equals(LegacyToastSheet.LOCATION)) LegacyToastSheet.ensure();
        else if (location.equals(LegacyBossBarSheet.LOCATION)) LegacyBossBarSheet.ensure();
    }
}
