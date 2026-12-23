package legacyconnector.v1_12_2.net.minecraft.client.renderer;

import legacyconnector.v1_12_2.net.minecraft.util.BlockRenderLayer;

/**
 * 1.12.2 VboRenderList: the chunk container that drew each queued chunk's vertex buffer. The 1.21 game owns the sections' buffers and draws
 * them in its own pass, so a layer here draws nothing of its own; the queue is emptied after the layer, as 1.12 emptied it.
 */
public class VboRenderList extends ChunkRenderContainer {
    @Override
    public void renderChunkLayer(BlockRenderLayer layer) {
        if (this.initialized) this.renderChunks.clear();
    }
}
