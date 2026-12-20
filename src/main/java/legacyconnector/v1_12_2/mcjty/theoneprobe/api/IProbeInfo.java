package legacyconnector.v1_12_2.mcjty.theoneprobe.api;

import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/** The One Probe 1.12.2 API (mcjty.theoneprobe.api): re-implemented in the shim; the probe info is shown through Jade. */
public interface IProbeInfo {
    String STARTLOC = "{*";
    String ENDLOC = "*}";

    ILayoutStyle defaultLayoutStyle();

    IProgressStyle defaultProgressStyle();

    ITextStyle defaultTextStyle();

    IItemStyle defaultItemStyle();

    IEntityStyle defaultEntityStyle();

    IIconStyle defaultIconStyle();

    IProbeInfo icon(ResourceLocation icon, int u, int v, int w, int h, IIconStyle style);

    IProbeInfo icon(ResourceLocation icon, int u, int v, int w, int h);

    IProbeInfo entity(String entityName, IEntityStyle style);

    IProbeInfo entity(String entityName);

    IProbeInfo entity(Entity entity, IEntityStyle style);

    IProbeInfo entity(Entity entity);

    IProbeInfo text(String text, ITextStyle style);

    IProbeInfo text(String text);

    IProbeInfo item(ItemStack stack, IItemStyle style);

    IProbeInfo item(ItemStack stack);

    IProbeInfo itemLabel(ItemStack stack, ITextStyle style);

    IProbeInfo itemLabel(ItemStack stack);

    IProbeInfo progress(int current, int max, IProgressStyle style);

    IProbeInfo progress(int current, int max);

    IProbeInfo progress(long current, long max, IProgressStyle style);

    IProbeInfo progress(long current, long max);

    IProbeInfo horizontal(ILayoutStyle style);

    IProbeInfo horizontal();

    IProbeInfo vertical(ILayoutStyle style);

    IProbeInfo vertical();

    IProbeInfo element(IElement element);
}
