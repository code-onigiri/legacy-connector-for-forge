package dev.modding.legacyconnector.util;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Forge's {@code Item.shouldCauseReequipAnimation(old, new, slotChanged)} up to 1.15.2 was asked with the shown and the held stack each client tick,
 * so an item saw every stack object the server's slot update put in the hand, also one with the same contents. Items use that call to carry client
 * state that is not in the tag (a gun's cooldown and "drawn" flag, kept in a capability) from the old object to the new one. 1.16 and later swap
 * a stack of equal contents in first ({@code ItemInHandRenderer.tick}) and the hook then gets the new stack twice: the state was lost after
 * each shot whose ammo count the client had already predicted, and the gun was drawn again before the next shot.
 */
public final class HeldStackSwap {
    /** A modern item standing for a legacy one, which knows whether the legacy item overrides the hook. */
    public interface Hosted {
        boolean legacyconnector$ownReequipHook();
    }

    /** Whether an in-place translated item class of a version before 1.16 has its own hook (a class of no such jar: false). */
    private static final ClassValue<Boolean> IN_PLACE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                Class<?> owner = type.getMethod("shouldCauseReequipAnimation", ItemStack.class, ItemStack.class, boolean.class).getDeclaringClass();
                return hookSawEverySwap(LegacyCallers.sourceVersion(owner));
            } catch (NoSuchMethodException | LinkageError e) {
                return false;
            }
        }
    };

    private HeldStackSwap() {}

    /** Whether the shown stack must stay until the item's hook was asked, though the held one has the same contents. */
    public static boolean hookSeesSwap(ItemStack shown, ItemStack held) {
        if (shown == held || shown.isEmpty() || held.isEmpty()) return false;
        Item item = shown.getItem();
        return item instanceof Hosted hosted ? hosted.legacyconnector$ownReequipHook() : IN_PLACE.get(item.getClass());
    }

    /** The in-place hosted versions whose hand renderer always asked the hook (vanilla's equal-contents swap came with 1.16). */
    static boolean hookSawEverySwap(String sourceVersion) {
        return sourceVersion.startsWith("1.13") || sourceVersion.startsWith("1.14") || sourceVersion.startsWith("1.15");
    }
}
