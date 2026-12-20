package legacyconnector.v1_12_2.net.minecraft.client.model;

/**
 * The vanilla 1.7.10 double chest model: 30 pixels wide on a 128x64 texture ({@code normal_double.png}), the knob in the middle. Drawn
 * with the single chest's geometry, a mod's double chest texture (Shadow World's) showed its lid's inside on top and the latch off centre.
 */
public class ModelLargeChest extends ModelChest {
    public ModelLargeChest() {
        super(30, 128, 16.0F);
    }
}
