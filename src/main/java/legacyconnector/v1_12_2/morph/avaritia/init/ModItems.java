package legacyconnector.v1_12_2.morph.avaritia.init;

import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122;

public class ModItems {
    public static final ItemStack redstoneSingularity = redstone();

    private static ItemStack redstone() {
        var item = BuiltInRegistries.ITEM.get(new ResourceLocation("avaritia", "singularity"));
        if (item == Items.AIR) return ItemStack.EMPTY;
        var stack = new net.minecraft.world.item.ItemStack(item);
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString("Id", "avaritia:redstone");
        return Stacks1122.fromModern(stack);
    }
}
