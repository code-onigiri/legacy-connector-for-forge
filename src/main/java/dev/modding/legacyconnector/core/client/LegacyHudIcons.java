package dev.modding.legacyconnector.core.client;

import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;

/**
 * The texture a legacy HUD handler finds bound. Up to 1.19.2 the game drew hearts, armour, food, bubbles, the bars and the crosshair from
 * {@code textures/gui/icons.png}, and Forge posted the events of these elements with that sheet bound (1.12.2 and 1.16.5 bound it before the event,
 * 1.18.2 and 1.19.2 in every overlay, so it was still bound from the one before). A handler that draws its own hearts blits the sheet's cells
 * without binding it. 1.21.1 draws sprites and leaves whatever texture was used last, and the cells came from that one.
 */
public final class LegacyHudIcons {
    private LegacyHudIcons() {}

    /** The layers once drawn from the sheet. Not the experience level: its number is text, which left the font bound. */
    private static final Set<ResourceLocation> LAYERS = Set.of(VanillaGuiOverlay.CROSSHAIR.id(), VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id(), VanillaGuiOverlay.JUMP_BAR.id(),
            VanillaGuiOverlay.EXPERIENCE_BAR.id(), VanillaGuiOverlay.PLAYER_HEALTH.id(), VanillaGuiOverlay.ARMOR_LEVEL.id(), VanillaGuiOverlay.FOOD_LEVEL.id(),
            VanillaGuiOverlay.MOUNT_HEALTH.id(), VanillaGuiOverlay.AIR_LEVEL.id());

    public static boolean drawnFromIcons(ResourceLocation layer) {
        return LAYERS.contains(layer);
    }
}
