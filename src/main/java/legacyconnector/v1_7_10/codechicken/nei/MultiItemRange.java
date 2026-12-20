package legacyconnector.v1_7_10.codechicken.nei;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

/**
 * NEI's list of item ranges (a mod's items grouped under a subset of NEI's item panel). The bridge to JEI has no item-panel subsets, so the ranges
 * are only kept: mods fill them while configuring NEI and hand them to {@link legacyconnector.v1_7_10.codechicken.nei.api.API#addSetRange}.
 */
public class MultiItemRange {
    private final List<ItemStack> stacks = new ArrayList<>();
    /** NEI 1.2.5-1.6.4: the id ranges of the constructor's string, matched by {@link #addItemIfInRange} (which subclasses override to filter). */
    private final List<ItemRange> ranges = new ArrayList<>();
    private boolean expanded;

    public MultiItemRange() {
    }

    /**
     * NEI 1.2.5-1.6.4: ranges written as text, {@code "[1-145]"}, {@code "[52]"}, {@code "[256-400],[2256-2267]"} (an entry may give damage values,
     * {@code "id:damage"} or {@code "id:first-last"}). Every item with an id of the ranges is offered to {@link #addItemIfInRange} once, when the
     * stacks are first read, as NEI's item scan did.
     */
    public MultiItemRange(String text) {
        if (text == null) return;
        for (String part : text.split("[\\[\\],;]")) {
            String s = part.trim();
            if (s.isEmpty()) continue;
            try {
                int colon = s.indexOf(':');
                if (colon >= 0) {
                    int id = Integer.parseInt(s.substring(0, colon).trim());
                    String[] d = s.substring(colon + 1).split("-");
                    int first = Integer.parseInt(d[0].trim());
                    ranges.add(new ItemRange(id, first, d.length > 1 ? Integer.parseInt(d[1].trim()) : first));
                } else {
                    String[] ids = s.split("-");
                    int first = Integer.parseInt(ids[0].trim());
                    ranges.add(ids.length > 1 ? new ItemRange(first, Integer.parseInt(ids[1].trim())) : new ItemRange(first));
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid item range: " + s, e);
            }
        }
    }

    /** NEI 1.2.5-1.6.4: adds the item (id, damage, tag) when one of the ranges holds it. Subclasses narrow it (blocks only, ...). */
    public void addItemIfInRange(int id, int damage, legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound tag) {
        for (ItemRange range : ranges) {
            if (!range.isItemInRange(id, damage)) continue;
            Item item = legacyconnector.v1_6_4.net.minecraft.util.Ids.item(id);
            if (item == null) return;
            ItemStack stack = new ItemStack(item, 1, damage);
            if (tag != null) stack.setTagCompound(tag);
            stacks.add(stack);
            return;
        }
    }

    /** The text ranges' items, offered to {@link #addItemIfInRange} in id order (damage values of a range, else the item's wildcard). */
    private void expand() {
        expanded = true;
        for (ItemRange range : List.copyOf(ranges)) {
            for (int id = Math.max(0, range.firstID); id <= range.lastID && id < 32000; id++) {
                if (legacyconnector.v1_6_4.net.minecraft.util.Ids.item(id) == null) continue;
                if (range.firstDamage < 0) addItemIfInRange(id, 32767, null);
                else for (int d = range.firstDamage; d <= range.lastDamage && d - range.firstDamage < 4096; d++) addItemIfInRange(id, d, null);
            }
        }
    }

    public MultiItemRange add(Item item) {
        if (item != null) stacks.add(new ItemStack(item, 1, 32767));
        return this;
    }

    public MultiItemRange add(Block block) {
        if (block != null) stacks.add(new ItemStack(block, 1, 32767));
        return this;
    }

    public MultiItemRange add(ItemStack stack) {
        if (stack != null) stacks.add(stack);
        return this;
    }

    public MultiItemRange add(MultiItemRange other) {
        if (other != null) stacks.addAll(other.stacks);
        return this;
    }

    /** NEI 1.4.7 / 1.5.2: a range of ids. */
    public MultiItemRange add(ItemRange range) {
        if (range != null) stacks.addAll(range.stacks());
        return this;
    }

    /** NEI 1.4.7 / 1.5.2: a collection of {@link ItemRange}s. */
    public MultiItemRange add(java.util.Collection<?> ranges) {
        if (ranges != null) for (Object o : ranges) if (o instanceof ItemRange r) add(r);
        return this;
    }

    /** The ranges the text constructor read. */
    public List<ItemRange> mcc$ranges() {
        return ranges;
    }

    public List<ItemStack> mcc$stacks() {
        if (!expanded && !ranges.isEmpty()) expand();
        return stacks;
    }
}
