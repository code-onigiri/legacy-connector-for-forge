package legacyconnector.v1_12_2.mcjty.theoneprobe.apiimpl.styles;

import legacyconnector.v1_12_2.mcjty.theoneprobe.api.IOverlayStyle;

public class OverlayStyle implements IOverlayStyle {
    private int borderOffset = 3;
    private int borderThickness = 2;
    private int borderColor = 0xff950b0b;
    private int boxColor = 0x55006699;
    private int leftX = 5;
    private int topY = 5;
    private int rightX = -1;
    private int bottomY = -1;

    @Override
    public IOverlayStyle borderOffset(int offset) {
        this.borderOffset = offset;
        return this;
    }

    @Override
    public int getBorderOffset() {
        return borderOffset;
    }

    @Override
    public IOverlayStyle borderThickness(int thickness) {
        this.borderThickness = thickness;
        return this;
    }

    @Override
    public int getBorderThickness() {
        return borderThickness;
    }

    @Override
    public IOverlayStyle borderColor(int color) {
        this.borderColor = color;
        return this;
    }

    @Override
    public int getBorderColor() {
        return borderColor;
    }

    @Override
    public IOverlayStyle boxColor(int color) {
        this.boxColor = color;
        return this;
    }

    @Override
    public int getBoxColor() {
        return boxColor;
    }

    @Override
    public IOverlayStyle location(int leftX, int topY, int rightX, int bottomY) {
        this.leftX = leftX;
        this.topY = topY;
        this.rightX = rightX;
        this.bottomY = bottomY;
        return this;
    }

    @Override
    public int getLeftX() {
        return leftX;
    }

    @Override
    public int getRightX() {
        return rightX;
    }

    @Override
    public int getTopY() {
        return topY;
    }

    @Override
    public int getBottomY() {
        return bottomY;
    }
}
