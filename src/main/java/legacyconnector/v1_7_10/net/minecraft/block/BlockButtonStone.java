package legacyconnector.v1_7_10.net.minecraft.block;

/** The stone button: pressed for 20 ticks, not pressed by arrows (1.7.10 {@code BlockButtonStone}; mods subclass it for their own buttons). */
public class BlockButtonStone extends BlockButton {
    /** The vanilla stone button's wrapper ({@code Blocks.stone_button} is a BlockButton, as mods cast it: ForgeMultipart's button part). */
    public BlockButtonStone(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
    }

    public BlockButtonStone() {
        super(false);
    }
}
