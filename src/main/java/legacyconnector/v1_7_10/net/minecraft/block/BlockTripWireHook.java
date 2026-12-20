package legacyconnector.v1_7_10.net.minecraft.block;

/**
 * Generated shell of the 1.7.10 class {@code net.minecraft.block.BlockTripWireHook}: correct type hierarchy for {@code instanceof} checks and
 * subclassing, legacy constructors, inherited default behaviour. Vanilla-specific logic is not ported yet.
 * Regenerate with tools/gen_vanilla_shims.py; replace with a hand-written class to add behaviour.
 */
public class BlockTripWireHook extends legacyconnector.v1_7_10.net.minecraft.block.Block {
    public BlockTripWireHook(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
    }

    protected BlockTripWireHook(legacyconnector.v1_7_10.net.minecraft.block.material.Material material) {
        super(material);
    }

    public BlockTripWireHook() {
        this(legacyconnector.v1_7_10.net.minecraft.block.material.Material.rock);
    }

    /** 1.7.10: the hook hangs on the wall behind the clicked side when that block is a normal cube (0 south, 1 west, 2 north, 3 east). */
    @Override
    public int onBlockPlaced(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ, int meta) {
        int result = 0;
        if (side == 2 && world.getBlock(x, y, z + 1).isNormalCube()) result = 2;
        if (side == 3 && world.getBlock(x, y, z - 1).isNormalCube()) result = 0;
        if (side == 4 && world.getBlock(x + 1, y, z).isNormalCube()) result = 1;
        if (side == 5 && world.getBlock(x - 1, y, z).isNormalCube()) result = 3;
        return result;
    }
}
