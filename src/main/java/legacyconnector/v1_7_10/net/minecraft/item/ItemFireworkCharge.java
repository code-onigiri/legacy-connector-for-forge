package legacyconnector.v1_7_10.net.minecraft.item;

import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.IIconRegister;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTBase;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagIntArray;
import legacyconnector.v1_7_10.net.minecraft.util.IIcon;
import legacyconnector.v1_7_10.net.minecraft.util.StatCollector;
import dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo;

/** A firework star: two layers, the second in the mean of the colours of its {@code Explosion} tag, which the tooltip lists. */
public class ItemFireworkCharge extends Item {
    private IIcon field_150904_a;

    public ItemFireworkCharge() {
    }

    public ItemFireworkCharge(VanillaInfo info) {
        super(info);
    }

    @Override
    public IIcon getIconFromDamageForRenderPass(int damage, int pass) {
        if (pass > 0 && mcc$vanilla == null) {
            // 1.4.7: the overlay is the tile after the star's own in the sprite sheet
            if (iconIndex >= 0) return dev.modding.legacyconnector.v1_6_4.bridge.SpriteSheets147.mcc$icon(this, iconIndex + 1);
            if (field_150904_a != null) return field_150904_a;
        }
        return super.getIconFromDamageForRenderPass(damage, pass);
    }

    @Override
    public int getColorFromItemStack(ItemStack stack, int pass) {
        if (pass != 1) return super.getColorFromItemStack(stack, pass);
        int[] colours = func_150903_a(stack, "Colors") instanceof NBTTagIntArray list ? list.getIntArray() : null;
        if (colours == null || colours.length == 0) return 9079434;
        if (colours.length == 1) return colours[0];
        int r = 0, g = 0, b = 0;
        for (int colour : colours) {
            r += colour >> 16 & 255;
            g += colour >> 8 & 255;
            b += colour & 255;
        }
        return r / colours.length << 16 | g / colours.length << 8 | b / colours.length;
    }

    @Override
    public boolean requiresMultipleRenderPasses() {
        return true;
    }

    /** A value of the stack's {@code Explosion} tag, or null. */
    public static NBTBase func_150903_a(ItemStack stack, String key) {
        NBTTagCompound tag = stack == null ? null : stack.getTagCompound();
        return tag == null || !tag.hasKey("Explosion", 10) ? null : tag.getCompoundTag("Explosion").getTag(key);
    }

    @Override
    public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean advanced) {
        if (mcc$vanillaShell()) {
            super.addInformation(stack, player, list, advanced);
            return;
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.hasKey("Explosion", 10)) func_150902_a(tag.getCompoundTag("Explosion"), list);
    }

    /** Adds what an {@code Explosion} tag says: shape, colours, fade colours, trail, twinkle. */
    public static void func_150902_a(NBTTagCompound explosion, List tooltip) {
        byte type = explosion.getByte("Type");
        tooltip.add(StatCollector.translateToLocal(type >= 0 && type <= 4 ? "item.fireworksCharge.type." + type : "item.fireworksCharge.type").trim());
        int[] colours = explosion.getIntArray("Colors");
        if (colours.length > 0) tooltip.add(mcc$names(colours));
        int[] fade = explosion.getIntArray("FadeColors");
        if (fade.length > 0) tooltip.add(StatCollector.translateToLocal("item.fireworksCharge.fadeTo") + " " + mcc$names(fade));
        if (explosion.getBoolean("Trail")) tooltip.add(StatCollector.translateToLocal("item.fireworksCharge.trail"));
        if (explosion.getBoolean("Flicker")) tooltip.add(StatCollector.translateToLocal("item.fireworksCharge.flicker"));
    }

    private static String mcc$names(int[] colours) {
        StringBuilder out = new StringBuilder();
        for (int colour : colours) {
            String name = "customColor";
            for (int i = 0; i < ItemDye.dyeColors.length; i++) if (ItemDye.dyeColors[i] == colour) name = ItemDye.dyeColorNames[i];
            if (out.length() > 0) out.append(", ");
            out.append(StatCollector.translateToLocal("item.fireworksCharge." + name));
        }
        return out.toString();
    }

    @Override
    public void registerIcons(IIconRegister register) {
        super.registerIcons(register);
        field_150904_a = register.registerIcon(getIconString() + "_overlay");
    }
}
