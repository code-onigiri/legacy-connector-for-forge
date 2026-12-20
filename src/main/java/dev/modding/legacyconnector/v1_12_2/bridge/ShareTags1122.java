package dev.modding.legacyconnector.v1_12_2.bridge;

import dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122BlockCore;
import dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122BlockItem;
import dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122Item;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Forge 1.12's share tag ({@code getNBTShareTag} / {@code readNBTShareTag}) bridged to Minecraft 1.20.1 {@link CompoundTag}.
 */
public final class ShareTags1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Items");
    private static final Map<Class<?>, Boolean> WRITES = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Boolean> READS = new ConcurrentHashMap<>();
    private static int failures;

    private ShareTags1122() {}

    static Item legacy(net.minecraft.world.item.Item modern) {
        if (modern instanceof Legacy1122Item i) return i.legacy();
        if (modern instanceof Legacy1122BlockItem b) return b.legacy();
        return null;
    }

    static boolean writesOwnTag(Item item) {
        return item != null && WRITES.computeIfAbsent(item.getClass(), c ->
                Legacy1122BlockCore.overrides(item, "getNBTShareTag", legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class)
                        || Legacy1122BlockCore.overrides(item, "getShareTag"));
    }

    static boolean readsOwnTag(Item item) {
        return item != null && READS.computeIfAbsent(item.getClass(), c ->
                Legacy1122BlockCore.overrides(item, "readNBTShareTag",
                        legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class, NBTTagCompound.class));
    }

    public static CompoundTag outgoing(ItemStack stack, CompoundTag original) {
        Item item = stack == null || stack.isEmpty() ? null : legacy(stack.getItem());
        if (!writesOwnTag(item)) return original;
        try {
            var legacyStack = Stacks1122.fromModern(stack);
            NBTTagCompound share = item.isDamageable() || item.getShareTag() ? item.getNBTShareTag(legacyStack) : null;
            return share == null ? null : share.mcc$modern().copy();
        } catch (RuntimeException | LinkageError e) {
            if (failures++ < 3) LOG.warn("The share tag of {} could not be made; the stack is sent whole: {}", item.getClass().getName(), e.toString());
            return original;
        }
    }

    public static ItemStack incoming(ItemStack stack) {
        Item item = stack == null || stack.isEmpty() ? null : legacy(stack.getItem());
        if (!readsOwnTag(item)) return stack;
        try {
            var legacyStack = Stacks1122.fromModern(stack);
            NBTTagCompound received = legacyStack.getTagCompound();
            var kept = legacyStack.copy();
            kept.setTagCompound(null);
            item.readNBTShareTag(kept, received == null ? null : received.copy());
            NBTTagCompound result = kept.getTagCompound();
            stack.setTag(result == null || result.isEmpty() ? null : result.mcc$modern().copy());
            return stack;
        } catch (RuntimeException | LinkageError e) {
            if (failures++ < 3) LOG.warn("readNBTShareTag of {} failed; the stack is kept as received: {}", item.getClass().getName(), e.toString());
            return stack;
        }
    }
}
