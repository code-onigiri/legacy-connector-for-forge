package legacyconnector.v1_12_2.mcjty.theoneprobe.apiimpl.elements;

import legacyconnector.v1_12_2.mcjty.theoneprobe.api.IIconStyle;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

public class ElementIcon extends BaseElement {
    private final ResourceLocation icon;
    private final int u;
    private final int v;
    private final int w;
    private final int h;
    private final IIconStyle style;

    public ElementIcon(ResourceLocation icon, int u, int v, int w, int h, IIconStyle style) {
        this.icon = icon;
        this.u = u;
        this.v = v;
        this.w = w;
        this.h = h;
        this.style = style;
    }

    public ResourceLocation getIcon() {
        return icon;
    }

    public int getU() {
        return u;
    }

    public int getV() {
        return v;
    }

    public int getW() {
        return w;
    }

    public int getH() {
        return h;
    }

    public IIconStyle getStyle() {
        return style;
    }

    @Override
    public int getID() {
        return 4;
    }
}
