package legacyconnector.v1_12_2.net.minecraftforge.common.brewing;

import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122;

/** Vanilla's brewing (potion mixes and container changes): the running game's own brewing table. */
public class VanillaBrewingRecipe implements IBrewingRecipe {
    @Override
    public boolean isInput(ItemStack stack) {
        var m = Stacks1122.toModern(stack);
        return !m.isEmpty() && net.minecraftforge.common.brewing.BrewingRecipeRegistry.isValidInput(m);
    }

    @Override
    public boolean isIngredient(ItemStack stack) {
        return net.minecraft.world.item.alchemy.PotionBrewing.isIngredient(Stacks1122.toModern(stack));
    }

    @Override
    public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
        if (input.isEmpty() || ingredient.isEmpty() || !isIngredient(ingredient)) return ItemStack.EMPTY;
        var modernInput = Stacks1122.toModern(input);
        var modernIngredient = Stacks1122.toModern(ingredient);
        if (!net.minecraft.world.item.alchemy.PotionBrewing.hasMix(modernInput, modernIngredient)) return ItemStack.EMPTY;
        return Stacks1122.fromModern(net.minecraft.world.item.alchemy.PotionBrewing.mix(modernIngredient, modernInput));
    }
}
