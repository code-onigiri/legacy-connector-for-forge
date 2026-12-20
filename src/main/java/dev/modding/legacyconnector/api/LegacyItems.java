package dev.modding.legacyconnector.api;

import java.util.Optional;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.api.internal.Convert;

/**
 * Item stack conversion between modern and legacy stacks. A legacy stack is an opaque {@code Object}: an instance of the
 * legacy version's own {@code net.minecraft.item.ItemStack}. Use it with {@link LegacyAccess} (e.g. as an argument of a legacy mod's
 * API) or hand it back to {@link #fromLegacy(Object)}.
 *
 * <p>Modern items that did not exist in the legacy version (copper ingot, amethyst shard) get a legacy stand-in item with a stable
 * identity: the same modern item always converts to the same legacy item and damage, so a legacy mod can key data by it
 * (Thaumcraft's aspects, ore dictionary entries, recipes).
 */
public final class LegacyItems {
    private LegacyItems() {}

    /**
     * The legacy stack for a modern one: its item, count, damage (metadata) and tag. Empty stacks convert to {@code null} for 1.7.10
     * (where an empty stack is {@code null}) and to {@code ItemStack.EMPTY} for 1.12.2. For 1.7.10 the result is a live view of the
     * modern stack (changes to the count or damage reach it); copy the modern stack first if that is unwanted.
     */
    public static Object toLegacy(ItemStack modern, LegacyVersion version) {
        return Convert.itemToLegacy(modern, version);
    }

    /** The modern stack for a legacy one ({@code null} or an empty legacy stack give {@link ItemStack#EMPTY}). A copy for 1.12.2, the backing stack for 1.7.10 views. */
    public static ItemStack fromLegacy(Object legacyStack) {
        return Convert.itemFromLegacy(legacyStack);
    }

    /**
     * The main-hand stack {@code player} started the block break of this tick with, or empty: when the break used the tool up, the stack in
     * the hand is already empty while the block's drop code runs, and legacy drop code asked the hand. Known on the server for every block
     * (any version, vanilla and modern blocks) and on the client for 1.7.10 blocks. API 0.5.
     */
    public static ItemStack breakingTool(Player player) {
        return dev.modding.legacyconnector.api.internal.Hosting.breakingTool(player);
    }

    /**
     * The modern attack speed the layer gives a legacy weapon or tool (attacks per second; 1.7.10 had no cooldown), or NaN when it gives
     * none: not a legacy item of the 1.7.10 family, or modern combat for legacy items is off ({@code items.modernCombat}). API 0.5.
     */
    public static double attackSpeed(Object legacyItem) {
        return dev.modding.legacyconnector.api.internal.Hosting.attackSpeed(legacyItem);
    }

    /**
     * The Forge ore dictionary name (1.7.10 and 1.12.2, and the older versions on the 1.7.10 shim) that stands for a common item
     * tag: {@code c:nuggets/copper} gives {@code nuggetCopper}, {@code c:ingots/iron} {@code ingotIron}. Empty when the tag follows no
     * convention the layer maps. A legacy recipe API that takes ore names (a {@code String} ingredient) then matches the tag's items,
     * since the layer's ore dictionary answers such names from the tag. Added in API 0.3.
     */
    public static Optional<String> oreName(TagKey<Item> tag) {
        return Optional.ofNullable(dev.modding.legacyconnector.v1_7_10.bridge.OreDictBridge.oreNameFor(tag.location()));
    }

    /**
     * A legacy item (1.7.10 and the versions that run on its shim) whose stacks are modern items, one per legacy damage value:
     * {@code modernByMeta[meta]} (a null entry and a damage past the array fall back to the first non-null item). A provider that stands in
     * for a legacy library (Thaumcraft 4's {@code ConfigItems.itemShard} as a native mod's crystal items) hands this item to the legacy
     * mods that build {@code new ItemStack(item, 1, meta)}; the modern stack converts back to the same legacy item and damage. Pass it to
     * {@link LegacyAccess#setStatic}. Added in API 0.4.
     *
     * @throws UnsupportedOperationException for a version other than 1.7.10, 1.6.4, 1.5.2, 1.4.7 and 1.2.5
     */
    public static Object legacyItemOf(LegacyVersion version, String legacyName, Item... modernByMeta) {
        requireShim(version);
        return dev.modding.legacyconnector.v1_7_10.bridge.ItemBridge.wrapModernSubtypes(legacyName, modernByMeta);
    }

    /**
     * Makes {@code legacyItem} the item of {@code legacyBlock}: {@code Item.getItemFromBlock(block)} and {@code new ItemStack(block, n, meta)}
     * then read it. For a block object a provider hands out in place of a legacy library's block. Both arguments are legacy objects; same
     * versions as {@link #legacyItemOf}. Added in API 0.4.
     */
    public static void setBlockItem(LegacyVersion version, Object legacyBlock, Object legacyItem) {
        requireShim(version);
        dev.modding.legacyconnector.v1_7_10.bridge.ItemBridge.aliasBlockItem(
                (legacyconnector.v1_7_10.net.minecraft.block.Block) legacyBlock, (legacyconnector.v1_7_10.net.minecraft.item.Item) legacyItem);
    }

    private static void requireShim(LegacyVersion version) {
        switch (version) {
            case V1_7_10, V1_7_2, V1_6_4, V1_5_2, V1_4_7, V1_2_5 -> { }
            default -> throw new UnsupportedOperationException("not available for " + version);
        }
    }
}
