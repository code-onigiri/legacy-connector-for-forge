package legacyconnector.v1_12_2.net.minecraft.client.renderer;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.chunk.RenderChunk;
import legacyconnector.v1_12_2.net.minecraft.util.BlockRenderLayer;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;

/**
 * 1.12.2 ChunkRenderContainer: the chunks of one block layer queued for drawing in a frame, relative to the view entity's position
 * ({@link #initialize}). The 1.21 game draws its terrain itself, so the game's own container ({@link RenderGlobal#renderContainer}) only collects:
 * a mod that resets it for its own view ({@code initialize}) or adds chunks to it reads back what 1.12 would have held.
 */
public abstract class ChunkRenderContainer {
    private double viewEntityX;
    private double viewEntityY;
    private double viewEntityZ;
    protected List<RenderChunk> renderChunks = new ArrayList<>(17424);
    protected boolean initialized;

    public void initialize(double viewEntityXIn, double viewEntityYIn, double viewEntityZIn) {
        this.initialized = true;
        this.renderChunks.clear();
        this.viewEntityX = viewEntityXIn;
        this.viewEntityY = viewEntityYIn;
        this.viewEntityZ = viewEntityZIn;
    }

    /** Moves the legacy model view to the chunk's corner, relative to the view entity (as 1.12 did before drawing the chunk's buffer). */
    public void preRenderChunk(RenderChunk renderChunkIn) {
        BlockPos pos = renderChunkIn.getPosition();
        GlStateManager.translate((float) (pos.getX() - this.viewEntityX), (float) (pos.getY() - this.viewEntityY), (float) (pos.getZ() - this.viewEntityZ));
    }

    public void addRenderChunk(RenderChunk renderChunkIn, BlockRenderLayer layer) {
        this.renderChunks.add(renderChunkIn);
    }

    public abstract void renderChunkLayer(BlockRenderLayer layer);
}
