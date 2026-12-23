package legacyconnector.v1_12_2.crafttweaker.api.minecraft;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Objects;
import java.util.List;
import legacyconnector.v1_12_2.crafttweaker.api.item.IIngredient;
import legacyconnector.v1_12_2.crafttweaker.api.item.IItemStack;
import legacyconnector.v1_12_2.crafttweaker.api.item.IngredientStack;
import legacyconnector.v1_12_2.crafttweaker.api.liquid.ILiquidDefinition;
import legacyconnector.v1_12_2.crafttweaker.api.liquid.ILiquidStack;
import legacyconnector.v1_12_2.crafttweaker.api.oredict.IOreDictEntry;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack;
import net.minecraft.nbt.CompoundTag;
import dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122;

/** Stack conversion at the boundary between CraftTweaker add-ons and Minecraft. */
public final class CraftTweakerMC {
    private CraftTweakerMC() {}

    public static IOreDictEntry getOreDict(String name) {
        return () -> name;
    }

    public static ItemStack getItemStack(IItemStack value) {
        if (value == null) return ItemStack.EMPTY;
        Object internal = value.getInternal();
        if (internal instanceof ItemStack stack) return stack.copy();
        if (internal instanceof net.minecraft.world.item.ItemStack modern) return Stacks1122.fromModern(modern.copy());
        throw new IllegalArgumentException("Not a valid item stack: " + value);
    }

    public static ItemStack getItemStack(IIngredient value) {
        if (value == null) return ItemStack.EMPTY;
        List<IItemStack> alternatives = value.getItems();
        return alternatives.isEmpty() ? ItemStack.EMPTY : getItemStack(alternatives.get(0));
    }

    public static IItemStack getIItemStack(ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : new StackValue(stack.copy(), null);
    }

    public static IItemStack getItemStack(Item item, int amount, int damage) {
        return getIItemStack(new ItemStack(item, amount, damage));
    }

    public static ItemStack[] getItemStacks(IItemStack... stacks) {
        return stacks == null ? null : getItemStacks(Arrays.asList(stacks));
    }

    public static ItemStack[] getItemStacks(List<IItemStack> stacks) {
        if (stacks == null) return null;
        ItemStack[] out = new ItemStack[stacks.size()];
        for (int i = 0; i < out.length; i++) {
            IItemStack value = stacks.get(i);
            if (value == null) out[i] = ItemStack.EMPTY;
            else if (value.getInternal() instanceof ItemStack stack && !stack.isEmpty()) out[i] = stack;
        }
        return out;
    }

    public static IItemStack[] getIItemStacks(ItemStack... stacks) {
        return stacks == null ? null : getIItemStacks(Arrays.asList(stacks));
    }

    public static IItemStack[] getIItemStacks(List<ItemStack> stacks) {
        return stacks == null ? null : stacks.stream().map(CraftTweakerMC::getIItemStack).toArray(IItemStack[]::new);
    }

    /** Accepts the stack exposed by CraftTweaker IItemStack.getInternal(). */
    public static IItemStack fromModern(net.minecraft.world.item.ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        ItemStack legacy = Stacks1122.fromModern(stack);
        if (stack.hasCustomHoverName()) legacy.setStackDisplayName(stack.getHoverName().getString());
        var projected = Stacks1122.toModern(legacy).getTag();
        var snapshot = new NativeSnapshot(stack.copy(), projected == null ? null : projected.copy());
        return new StackValue(legacy, snapshot);
    }

    /** Supplies a Minecraft stack suitable for CraftTweaker IItemStack.of(stack). */
    public static net.minecraft.world.item.ItemStack toModern(IItemStack stack) {
        var converted = Stacks1122.toModern(getItemStack(stack));
        if (converted.isEmpty() || !(stack instanceof StackValue value) || value.snapshot == null) return converted;
        return value.snapshot.restore(converted);
    }

    // Native NBT can have entries with no 1.12 representation.
    // Keep those from the source and overlay only changes the legacy consumer actually made.
    private record NativeSnapshot(net.minecraft.world.item.ItemStack source, CompoundTag originalProjection) {
        net.minecraft.world.item.ItemStack restore(net.minecraft.world.item.ItemStack converted) {
            var result = new net.minecraft.world.item.ItemStack(converted.getItem(), converted.getCount());
            CompoundTag base = source.getTag() != null ? source.getTag().copy() : new CompoundTag();
            CompoundTag orig = originalProjection != null ? originalProjection : new CompoundTag();
            CompoundTag curr = converted.getTag() != null ? converted.getTag() : new CompoundTag();
            var keys = new HashSet<String>();
            keys.addAll(orig.getAllKeys());
            keys.addAll(curr.getAllKeys());
            for (var key : keys) {
                if (!Objects.equals(orig.get(key), curr.get(key))) {
                    var val = curr.get(key);
                    if (val == null) base.remove(key);
                    else base.put(key, val.copy());
                }
            }
            if (!base.isEmpty()) result.setTag(base);
            return result;
        }
    }

    private record LiquidValue(FluidStack stack) implements ILiquidStack {
        @Override public ILiquidDefinition getDefinition() {
            String name = stack.getFluid().getName();
            return () -> name;
        }
        @Override public Object getInternal() { return stack; }
        @Override public int getAmount() { return stack.amount; }
    }

    public static FluidStack getLiquidStack(ILiquidStack value) {
        if (value == null) return null;
        Object internal = value.getInternal();
        if (internal instanceof FluidStack stack) return stack.copy();
        return null;
    }

    public static ILiquidStack getILiquidStack(FluidStack stack) {
        return stack == null ? null : new LiquidValue(stack.copy());
    }

    // Early 1.12 registry callbacks can create stacks before the modern registry has their flattened item.
    // Keep the legacy stack intact until a native consumer actually asks for it.
    private record StackValue(ItemStack stack, NativeSnapshot snapshot) implements IItemStack {
        @Override public Object getInternal() { return stack; }
        @Override public int getAmount() { return stack.getCount(); }
        @Override public String getName() { return stack.getTranslationKey(); }
        @Override public String getDisplayName() { return stack.getDisplayName(); }
        @Override public int getDamage() { return stack.getItemDamage(); }
        @Override public int getMetadata() { return stack.getMetadata(); }
        @Override public int getMaxStackSize() { return stack.getMaxStackSize(); }
        @Override public boolean isEmpty() { return stack.isEmpty(); }
        @Override public boolean hasTag() { return stack.hasTagCompound(); }

        @Override
        public IItemStack withDamage(int damage) {
            ItemStack copy = stack.copy();
            copy.setItemDamage(damage);
            return new StackValue(copy, snapshot);
        }

        @Override
        public IItemStack withAmount(int amount) {
            ItemStack copy = stack.copy();
            copy.setCount(amount);
            return new StackValue(copy, snapshot);
        }
    }
}
