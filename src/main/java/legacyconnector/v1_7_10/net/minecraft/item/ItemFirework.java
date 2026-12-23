package legacyconnector.v1_7_10.net.minecraft.item;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.entity.item.EntityFireworkRocket;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.entity.player.PlayerCapabilities;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagList;
import legacyconnector.v1_7_10.net.minecraft.util.StatCollector;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo;

/** A firework rocket: used on a block it starts there with the explosions of its {@code Fireworks} tag, which the tooltip lists. */
public class ItemFirework extends Item {
    public ItemFirework() {
    }

    public ItemFirework(VanillaInfo info) {
        super(info);
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
        if (mcc$vanillaShell()) return super.onItemUse(stack, player, world, x, y, z, side, hitX, hitY, hitZ);
        if (world.isRemote) return false;
        world.spawnEntityInWorld(new EntityFireworkRocket(world, x + hitX, y + hitY, z + hitZ, stack));
        if (!PlayerCapabilities.mcc$get$isCreativeMode(player.capabilities)) stack.mcc$setCount(stack.mcc$count() - 1);
        return true;
    }

    @Override
    public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean advanced) {
        if (mcc$vanillaShell()) {
            super.addInformation(stack, player, list, advanced);
            return;
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey("Fireworks", 10)) return;
        NBTTagCompound fireworks = tag.getCompoundTag("Fireworks");
        if (fireworks.hasKey("Flight", 99)) list.add(StatCollector.translateToLocal("item.fireworks.flight") + " " + fireworks.getByte("Flight"));
        NBTTagList explosions = fireworks.getTagList("Explosions", 10);
        if (explosions != null) {
            for (int i = 0; i < explosions.tagCount(); i++) {
                List<String> lines = new ArrayList<>();
                ItemFireworkCharge.func_150902_a(explosions.getCompoundTagAt(i), lines);
                for (int n = 0; n < lines.size(); n++) list.add(n == 0 ? lines.get(n) : "  " + lines.get(n));
            }
        }
    }
}
