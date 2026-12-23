package legacyconnector.v1_12_2.net.minecraft.item;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.client.util.ITooltipFlag;
import legacyconnector.v1_12_2.net.minecraft.entity.item.EntityFireworkRocket;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagList;
import legacyconnector.v1_12_2.net.minecraft.util.ActionResult;
import legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.util.EnumHand;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.util.text.translation.I18n;
import legacyconnector.v1_12_2.net.minecraft.world.World;

/** 1.12.2 firework rocket: starts from the block it is used on, or pushes a gliding player. */
public class ItemFirework extends Item {
    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        if (!worldIn.isRemote) {
            ItemStack stack = player.getHeldItem(hand);
            worldIn.spawnEntity(new EntityFireworkRocket(worldIn, pos.getX() + hitX, pos.getY() + hitY, pos.getZ() + hitZ, stack));
            if (!mcc$creative(player)) stack.shrink(1);
        }
        return EnumActionResult.SUCCESS;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer playerIn, EnumHand handIn) {
        ItemStack stack = playerIn.getHeldItem(handIn);
        if (!playerIn.isElytraFlying()) return new ActionResult<>(EnumActionResult.PASS, stack);
        if (!worldIn.isRemote) {
            worldIn.spawnEntity(new EntityFireworkRocket(worldIn, stack, playerIn));
            if (!mcc$creative(playerIn)) stack.shrink(1);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, playerIn.getHeldItem(handIn));
    }

    private static boolean mcc$creative(EntityPlayer player) {
        var p = player.mcc$player();
        return p != null && p.getAbilities().instabuild;
    }

    @Override
    public void addInformation(ItemStack stack, World worldIn, List<String> list, ITooltipFlag flagIn) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey("Fireworks", 10)) return;
        NBTTagCompound fireworks = tag.getCompoundTag("Fireworks");
        if (fireworks.hasKey("Flight", 99)) list.add(I18n.translateToLocal("item.fireworks.flight") + " " + fireworks.getByte("Flight"));
        NBTTagList explosions = fireworks.getTagList("Explosions", 10);
        if (explosions != null) {
            for (int i = 0; i < explosions.tagCount(); i++) {
                List<String> lines = new ArrayList<>();
                ItemFireworkCharge.addExplosionInfo(explosions.getCompoundTagAt(i), lines);
                for (int n = 0; n < lines.size(); n++) list.add(n == 0 ? lines.get(n) : "  " + lines.get(n));
            }
        }
    }
}
