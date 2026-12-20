package legacyconnector.v1_7_10.net.minecraft.item;

import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.entity.player.PlayerCapabilities;
import legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntitySnowball;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/** The snowball: thrown on right click; stacks to 16. Mods subclass it for their own throwables (and override the throw). */
public class ItemSnowball extends Item {
    public ItemSnowball(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
    }

    public ItemSnowball() {
        super();
        this.maxStackSize = 16;
        setCreativeTab(legacyconnector.v1_7_10.net.minecraft.creativetab.CreativeTabs.tabMisc);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (mcc$vanilla != null) return super.onItemRightClick(stack, world, player);
        if (!PlayerCapabilities.mcc$get$isCreativeMode(player.capabilities)) stack.mcc$setCount(stack.mcc$count() - 1);
        world.playSoundAtEntity(player, "random.bow", 0.5F, 0.4F / (itemRand.nextFloat() * 0.4F + 0.8F));
        if (!world.isRemote) world.spawnEntityInWorld(new EntitySnowball(world, player));
        return stack;
    }
}
