package legacyconnector.v1_7_10.net.minecraft.block;

/**
 * The 1.7.10 class {@code net.minecraft.block.BlockPistonExtension} (hand-written: do not regenerate): type hierarchy for {@code instanceof}
 * checks and subclassing, legacy constructors, the head-texture override and the vanilla icons.
 */
public class BlockPistonExtension extends legacyconnector.v1_7_10.net.minecraft.block.Block {
    public BlockPistonExtension(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
    }

    protected BlockPistonExtension(legacyconnector.v1_7_10.net.minecraft.block.material.Material material) {
        super(material);
    }

    public BlockPistonExtension() {
        this(legacyconnector.v1_7_10.net.minecraft.block.material.Material.piston);
    }

    /** The facing (0-5) of a piston head's metadata (bit 3 marks a sticky head). */
    public static int getDirectionMeta(int meta) {
        return meta & 7;
    }

    private legacyconnector.v1_7_10.net.minecraft.util.IIcon mcc$headTexture;

    /** {@code func_150086_a} (1.6.4: {@code setHeadTexture}): the icon of the head's face while a piston with a mod's head extends, until {@link #clearHeadTexture()}. */
    public void func_150086_a(legacyconnector.v1_7_10.net.minecraft.util.IIcon icon) {
        this.mcc$headTexture = icon;
    }

    /** Goes back to the vanilla head icons. */
    public void clearHeadTexture() {
        this.mcc$headTexture = null;
    }

    /**
     * As 1.7.10: the head's face (the override while one is set, else the sticky or normal piston top by bit 3), the plain piston top on the
     * back, the piston side elsewhere. A mod's own piston head that extends this class without icons of its own draws with these.
     */
    @Override
    public legacyconnector.v1_7_10.net.minecraft.util.IIcon getIcon(int side, int meta) {
        int facing = getDirectionMeta(meta);
        if (side == facing) {
            legacyconnector.v1_7_10.net.minecraft.util.IIcon override = mcc$headTexture;
            if (override != null) return override;
            return BlockPistonBase.getPistonBaseIcon((meta & 8) != 0 ? "piston_top_sticky" : "piston_top_normal");
        }
        return BlockPistonBase.getPistonBaseIcon(facing < 6 && side == (facing ^ 1) ? "piston_top_normal" : "piston_side");
    }
}
