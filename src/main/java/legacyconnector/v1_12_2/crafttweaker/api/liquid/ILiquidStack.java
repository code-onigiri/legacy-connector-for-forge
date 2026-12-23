package legacyconnector.v1_12_2.crafttweaker.api.liquid;

import java.util.List;
import legacyconnector.v1_12_2.crafttweaker.api.item.IIngredient;
import legacyconnector.v1_12_2.crafttweaker.api.item.IItemStack;
import legacyconnector.v1_12_2.crafttweaker.api.minecraft.CraftTweakerMC;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidRegistry;

/** CraftTweaker 4's liquid stack. An implementation that only names its liquid is one millibucket of it, like {@code <liquid:name>} in a script. */
public interface ILiquidStack extends IIngredient {
    ILiquidDefinition getDefinition();

    default String getName() {
        return getDefinition().getName();
    }

    default String getDisplayName() {
        var stack = CraftTweakerMC.getLiquidStack(this);
        return stack == null ? getName() : stack.getLocalizedName();
    }

    @Override
    default int getAmount() {
        return 1;
    }

    default ILiquidStack withAmount(int amount) {
        var stack = CraftTweakerMC.getLiquidStack(this);
        if (stack == null) return this;
        stack.amount = amount;
        return CraftTweakerMC.getILiquidStack(stack);
    }

    @Override
    default IIngredient amount(int amount) {
        return withAmount(amount);
    }

    /** The Forge {@code FluidStack}; null when no fluid of that name exists. */
    @Override
    default Object getInternal() {
        return FluidRegistry.getFluidStack(getName(), getAmount());
    }

    @Override
    default List<IItemStack> getItems() {
        return List.of();
    }

    @Override
    default List<ILiquidStack> getLiquids() {
        return List.of(this);
    }
}
