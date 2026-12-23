package legacyconnector.v1_12_2.net.minecraft.client.renderer;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.chunk.IRenderChunkFactory;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.chunk.RenderChunk;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.World;

/**
 * 1.12.2 ViewFrustum: the grid of render chunks around the camera. The 1.21 game keeps that grid itself (its sections, placed by the game), so
 * the game's frustum ({@link RenderGlobal#viewFrustum}) is a view of it: its chunks are views of the game's sections and it moves nothing.
 * What it does keep is 1.12's stream of changes: every section the game marks dirty passes through {@link #markBlocksForUpdate} with the
 * section's block range, as 1.12's RenderGlobal passed block changes, so a mod that hooks it (SecurityCraft marks its camera feeds' own
 * chunks there) hears them. A mod's own call marks the game's sections.
 */
public class ViewFrustum {
    protected final RenderGlobal renderGlobal;
    protected final World world;
    protected int countChunksY;
    protected int countChunksX;
    protected int countChunksZ;
    /** A change the game made is being passed on: the game's sections are marked already. */
    private static boolean mcc$fromGame;

    public ViewFrustum(World worldIn, int renderDistanceChunks, RenderGlobal renderGlobalIn, IRenderChunkFactory renderChunkFactory) {
        this.renderGlobal = renderGlobalIn;
        this.world = worldIn;
        this.setCountChunksXYZ(renderDistanceChunks);
        this.createRenderChunks(renderChunkFactory);
    }

    /** The game places its own sections; none are made here. */
    protected void createRenderChunks(IRenderChunkFactory renderChunkFactory) {
    }

    /** The game's sections are the game's to free. */
    public void deleteGlResources() {
    }

    protected void setCountChunksXYZ(int renderDistanceChunks) {
        int i = renderDistanceChunks * 2 + 1;
        this.countChunksX = i;
        this.countChunksY = 16;
        this.countChunksZ = i;
    }

    /**
     * Phantom: the grid's chunks ({@link #mcc$get$renderChunks}): views of the game's sections, in the game's grid order.
     */
    @Deprecated
    public RenderChunk[] renderChunks;

    public static RenderChunk[] mcc$get$renderChunks(ViewFrustum f) {
        var lr = net.minecraft.client.Minecraft.getInstance().levelRenderer;
        var area = lr == null ? null : ((dev.modding.legacyconnector.mixin.LevelRendererSecondViewAccess) lr).legacyconnector$viewArea();
        if (area == null) return new RenderChunk[0];
        var sections = area.chunks;
        RenderChunk[] out = new RenderChunk[sections.length];
        for (int i = 0; i < sections.length; i++) out[i] = sections[i] == null ? null : RenderChunk.mcc$view(sections[i]);
        return out;
    }

    public static void mcc$set$renderChunks(ViewFrustum f, RenderChunk[] chunks) {
    }

    /** The game moves its sections with the camera. */
    public void updateChunkPositions(double viewEntityX, double viewEntityZ) {
    }

    /** Marks the render chunks of a block range for an update: the game's sections in it. */
    public void markBlocksForUpdate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, boolean updateImmediately) {
        if (mcc$fromGame) return;
        var lr = net.minecraft.client.Minecraft.getInstance().levelRenderer;
        if (lr == null) return;
        mcc$fromGame = true;
        try {
            for (int sx = Math.floorDiv(minX, 16); sx <= Math.floorDiv(maxX, 16); sx++)
                for (int sy = Math.floorDiv(minY, 16); sy <= Math.floorDiv(maxY, 16); sy++)
                    for (int sz = Math.floorDiv(minZ, 16); sz <= Math.floorDiv(maxZ, 16); sz++)
                        lr.setSectionDirty(sx, sy, sz);
        } finally {
            mcc$fromGame = false;
        }
    }

    /** The game marked a section dirty: passed on as 1.12 passed a block change, with the section's block range. */
    public void mcc$gameMarked(int sectionX, int sectionY, int sectionZ, boolean immediate) {
        if (mcc$fromGame) return;
        mcc$fromGame = true;
        try {
            int x = sectionX << 4, y = sectionY << 4, z = sectionZ << 4;
            markBlocksForUpdate(x, y, z, x + 15, y + 15, z + 15, immediate);
        } finally {
            mcc$fromGame = false;
        }
    }

    protected RenderChunk getRenderChunk(BlockPos pos) {
        var section = dev.modding.legacyconnector.client.SecondWorldView.gameSectionAt(pos.getX() & ~15, pos.getY() & ~15, pos.getZ() & ~15);
        return section == null ? null : RenderChunk.mcc$view(section);
    }
}
