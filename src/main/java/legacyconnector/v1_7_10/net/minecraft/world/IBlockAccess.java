package legacyconnector.v1_7_10.net.minecraft.world;

import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity;
import legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection;

public interface IBlockAccess {
    Block getBlock(int x, int y, int z);

    TileEntity getTileEntity(int x, int y, int z);

    int getLightBrightnessForSkyBlocks(int x, int y, int z, int min);

    int getBlockMetadata(int x, int y, int z);

    int isBlockProvidingPowerTo(int x, int y, int z, int side);

    boolean isAirBlock(int x, int y, int z);

    int getHeight();

    legacyconnector.v1_7_10.net.minecraft.world.biome.BiomeGenBase getBiomeGenForCoords(int x, int z);

    boolean extendedLevelsInChunkCache();

    /** Minecraft 1.7.2 only: the vector pool of the world (see {@link legacyconnector.v1_7_10.net.minecraft.util.Vec3Pool}). */
    default legacyconnector.v1_7_10.net.minecraft.util.Vec3Pool getWorldVec3Pool() {
        return legacyconnector.v1_7_10.net.minecraft.util.Vec3Pool.INSTANCE;
    }

    /** A default so that a mod's own pre-1.7 view of the world, which never had the method, answers from the block it names. */
    default boolean isSideSolid(int x, int y, int z, ForgeDirection side, boolean defaultValue) {
        Block block = getBlock(x, y, z);
        return block == null ? defaultValue : block.isSideSolid(this, x, y, z, side);
    }

    /** The weak redstone signal the modern block at a position gives toward a side ({@code BlockState.getSignal}); vanilla blocks as power sources for legacy mods. */
    default int mcc$weakSignal(int x, int y, int z, int side) {
        return 0;
    }

    /**
     * The modern block state at a loaded position, and the modern view to ask it about it (its shapes): null where the view has none or the
     * chunk is not loaded. Vanilla blocks answer legacy queries (collision boxes, bounds, passability) from it.
     */
    default net.minecraft.world.level.block.state.BlockState mcc$modernState(int x, int y, int z) {
        return null;
    }

    default net.minecraft.world.level.BlockGetter mcc$blockGetter() {
        return null;
    }

    /** The biome-blended tint of the modern world at a position: kind 0 grass, 1 foliage; white where unknown. */
    default int mcc$blockTint(int x, int y, int z, int kind) {
        return 0xFFFFFF;
    }
}
