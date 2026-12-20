package legacyconnector.v1_12_2.net.minecraft.client.model;

/** The vanilla 1.7.10 single chest model (texture 64x64). */
public class ModelChest extends ModelBase {
    public ModelRenderer chestLid;
    public ModelRenderer chestBelow;
    public ModelRenderer chestKnob;

    public ModelChest() {
        this(14, 64, 8.0F);
    }

    /**
     * The chest of {@code width} pixels (14 single, 30 double: {@link ModelLargeChest}) on a texture {@code textureWidth} wide, knob at
     * {@code knobX}: 1.7.10's two models, built once each so the parts mods animate are the only ones in {@code boxList}.
     */
    protected ModelChest(int width, int textureWidth, float knobX) {
        chestLid = new ModelRenderer(this, 0, 0).setTextureSize(textureWidth, 64);
        chestLid.addBox(0.0F, -5.0F, -14.0F, width, 5, 14, 0.0F);
        chestLid.rotationPointX = 1.0F;
        chestLid.rotationPointY = 7.0F;
        chestLid.rotationPointZ = 15.0F;
        chestKnob = new ModelRenderer(this, 0, 0).setTextureSize(textureWidth, 64);
        chestKnob.addBox(-1.0F, -2.0F, -15.0F, 2, 4, 1, 0.0F);
        chestKnob.rotationPointX = knobX;
        chestKnob.rotationPointY = 7.0F;
        chestKnob.rotationPointZ = 15.0F;
        chestBelow = new ModelRenderer(this, 0, 19).setTextureSize(textureWidth, 64);
        chestBelow.addBox(0.0F, 0.0F, 0.0F, width, 10, 14, 0.0F);
        chestBelow.rotationPointX = 1.0F;
        chestBelow.rotationPointY = 6.0F;
        chestBelow.rotationPointZ = 1.0F;
    }

    public void renderAll() {
        chestKnob.rotateAngleX = chestLid.rotateAngleX;
        chestLid.render(0.0625F);
        chestKnob.render(0.0625F);
        chestBelow.render(0.0625F);
    }
}
