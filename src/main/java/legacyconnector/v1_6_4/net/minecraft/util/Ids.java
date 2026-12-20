package legacyconnector.v1_6_4.net.minecraft.util;

import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.init.Blocks;
import legacyconnector.v1_7_10.net.minecraft.item.Item;

/** Minimal compatibility bridge for 1.7.10 shim helpers that query numeric IDs. */
public final class Ids {
    private Ids() {}

    public static Block block(int id) {
        return Block.getBlockById(id);
    }

    public static Block blockOrAir(int id) {
        Block b = Block.getBlockById(id);
        return b == null ? Blocks.air : b;
    }

    public static java.util.function.Supplier<Block> lazyBlock(int id) {
        return () -> blockOrAir(id);
    }

    public static int blockId(Block block) {
        return block == null ? 0 : Block.getIdFromBlock(block);
    }

    public static Item item(int id) {
        return Item.getItemById(id);
    }

    public static int itemId(Item item) {
        return item == null ? 0 : Item.getIdFromItem(item);
    }

    public static boolean idEraClass(Class<?> cls) {
        return false;
    }

    public static String modVersionOnStack() {
        return null;
    }
}
