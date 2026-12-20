package legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry;

import com.google.common.collect.BiMap;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.item.Item;

/** 1.11.2's {@code GameData} (1.12 moved what remained to {@code net.minecraftforge.registries.GameData}): the registry views mods read names from. */
public class GameData {
    private static volatile FMLControlledNamespacedRegistry<Item> items;
    private static volatile FMLControlledNamespacedRegistry<Block> blocks;

    public static FMLControlledNamespacedRegistry<Item> getItemRegistry() {
        if (items == null) items = new FMLControlledNamespacedRegistry<>(ForgeRegistries.ITEMS);
        return items;
    }

    public static FMLControlledNamespacedRegistry<Block> getBlockRegistry() {
        if (blocks == null) blocks = new FMLControlledNamespacedRegistry<>(ForgeRegistries.BLOCKS);
        return blocks;
    }

    public static BiMap<Block, Item> getBlockItemMap() {
        return legacyconnector.v1_12_2.net.minecraftforge.registries.GameData.getBlockItemMap();
    }
}
