package legacyconnector.v1_12_2.mcjty.theoneprobe.apiimpl.styles;

import legacyconnector.v1_12_2.mcjty.theoneprobe.api.IIconStyle;

public class IconStyle implements IIconStyle {
    private int width = 16;
    private int height = 16;
    private int textureWidth = 256;
    private int textureHeight = 256;

    @Override
    public IIconStyle width(int w) {
        this.width = w;
        return this;
    }

    @Override
    public IIconStyle height(int h) {
        this.height = h;
        return this;
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public IIconStyle textureWidth(int w) {
        this.textureWidth = w;
        return this;
    }

    @Override
    public IIconStyle textureHeight(int h) {
        this.textureHeight = h;
        return this;
    }

    @Override
    public int getTextureWidth() {
        return textureWidth;
    }

    @Override
    public int getTextureHeight() {
        return textureHeight;
    }
}
