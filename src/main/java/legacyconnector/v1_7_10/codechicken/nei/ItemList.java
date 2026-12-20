package legacyconnector.v1_7_10.codechicken.nei;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ListMultimap;
import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

/**
 * NEI's list of every item (a stack per item and subtype) and {@code itemMap}, the same stacks grouped by item (handlers expand a wildcard
 * damage through it); both filled by the NEI bridge before the mods' NEI plugins run.
 */
public class ItemList {
    public static List<ItemStack> items = new ArrayList<>();
    public static ListMultimap<Item, ItemStack> itemMap = ArrayListMultimap.create();

    /** Sets {@link #items} and rebuilds {@link #itemMap} from it. */
    public static void mcc$fill(List<ItemStack> all) {
        ListMultimap<Item, ItemStack> map = ArrayListMultimap.create();
        for (ItemStack s : all) if (s != null && s.getItem() != null) map.put(s.getItem(), s);
        items = all;
        itemMap = map;
    }
}
