package dev.modding.legacyconnector.core.client;

import net.minecraft.client.Minecraft;

/**
 * Whether a frame is one legacy FML posted its {@code RenderTickEvent} for. 1.7.10 and 1.12.2 posted it only from the game loop's frames, and
 * {@code Minecraft.loadWorld} set the render view entity together with the world, drawing its loading screen without a render tick: no legacy
 * handler saw a world without a render view entity. 1.21.1 draws frames inside {@code setLevel} (a respawn into another dimension) and
 * {@code disconnect} through {@code runTick} while the camera entity is still null; handlers that check only the world then read the null
 * view entity (Sync's camera zoom: {@code mc.getRenderViewEntity().rotationYaw}). Such frames post no legacy render tick.
 */
public final class LegacyRenderTicks {
    private LegacyRenderTicks() {}

    /** True for a frame drawn while a level is set but no camera entity is: a world change in progress. */
    public static boolean transitionFrame() {
        Minecraft mc = Minecraft.getInstance();
        return mc != null && transition(mc.level != null, mc.getCameraEntity() != null);
    }

    /** The rule, apart from the client: a level without a camera entity. */
    static boolean transition(boolean hasLevel, boolean hasCamera) {
        return hasLevel && !hasCamera;
    }
}
