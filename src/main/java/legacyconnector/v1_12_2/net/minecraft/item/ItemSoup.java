package legacyconnector.v1_12_2.net.minecraft.item;

/**
 * 1.12.2 soup: food in a bowl, one per stack; eating it leaves the bowl (the modern food component's "converts to", so the eating itself
 * stays the game's).
 */
public class ItemSoup extends ItemFood {
    public ItemSoup(int healAmount) {
        super(healAmount, false);
        setMaxStackSize(1);
    }

    /** Reached only from a mod's override calling super (see {@link ItemFood#onItemUseFinish}): the soup's bowl is left. */
    @Override
    public ItemStack onItemUseFinish(ItemStack stack, legacyconnector.v1_12_2.net.minecraft.world.World world,
            legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase entity) {
        return mcc$bowl(super.onItemUseFinish(stack, world, entity));
    }

    @Override
    public ItemStack onItemUseFinish(ItemStack stack, legacyconnector.v1_12_2.net.minecraft.world.World world,
            legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer player) {
        return mcc$bowl(super.onItemUseFinish(stack, world, player));
    }

    private static ItemStack mcc$bowl(ItemStack left) {
        return left.isEmpty() ? new ItemStack(legacyconnector.v1_12_2.net.minecraft.init.Items.BOWL) : left;
    }
}
