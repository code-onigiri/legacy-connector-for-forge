package dev.modding.legacyconnector.v1_12_2.bridge;

import net.minecraft.world.InteractionResult;

/**
 * A right click on a block that a 1.12.2 item or event handler answered with FAIL. The 1.9 to 1.12.2 client ended the click on SUCCESS only: after
 * FAIL (and PASS) it went on to the held item's {@code onItemRightClick} and then to the other hand. Since 1.13 FAIL ends it. The answer itself
 * stays FAIL, because it also keeps the block and {@code onItemUse} out after {@code onItemUseFirst}; only the client's click reads it as "go on".
 * Used on the client's thread only.
 */
public final class FailedClick1122 {
    private static boolean failed;

    private FailedClick1122() {}

    /** A click on a block begins. */
    public static void begin() {
        failed = false;
    }

    /** Legacy code answered a click on a block. */
    public static InteractionResult answered(InteractionResult result, boolean clientSide) {
        if (clientSide) failed = result == InteractionResult.FAIL;
        return result;
    }

    /** What the client's click goes by once the game has its result. */
    public static InteractionResult forClick(InteractionResult result) {
        boolean legacy = failed;
        failed = false;
        return legacy && result == InteractionResult.FAIL ? InteractionResult.PASS : result;
    }
}
