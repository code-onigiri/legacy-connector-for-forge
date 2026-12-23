package dev.modding.legacyconnector.core;

import com.google.common.collect.MapMaker;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Up to 1.8 a right-click on an entity was one event. Since 1.9 the game asks for the main hand and, when that did nothing, for the off hand:
 * the legacy event is posted for the main hand only, and its cancelling also stops the off hand's turn of the same click.
 */
public final class EntityClickOnce {
    /** Player to the entity whose click was canceled last. By identity: the client's and the server's player of a single player game are equal. */
    private static final Map<Object, Object> CANCELED = new MapMaker().weakKeys().weakValues().makeMap();

    private EntityClickOnce() {}

    /** Whether the interaction is canceled; {@code post} posts the legacy event and says whether it was canceled. */
    public static boolean canceled(Object player, Object target, boolean mainHand, BooleanSupplier post) {
        if (!mainHand) return CANCELED.get(player) == target;
        if (post.getAsBoolean()) {
            CANCELED.put(player, target);
            return true;
        }
        CANCELED.remove(player);
        return false;
    }
}
