package legacyconnector.v1_12_2.net.minecraft.client.renderer.chunk;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.RenderGlobal;
import legacyconnector.v1_12_2.net.minecraft.util.BlockRenderLayer;
import legacyconnector.v1_12_2.net.minecraft.world.World;

/**
 * 1.12.2 ListedRenderChunk: a render chunk drawn through display lists (the renderer without vertex buffer objects). A mod creates one like
 * any RenderChunk (detached, see {@link RenderChunk}); the 1.21 game keeps no display lists, so it has none ({@code -1}, as 1.12 answered
 * for an empty layer).
 */
public class ListedRenderChunk extends RenderChunk {
    public ListedRenderChunk(World worldIn, RenderGlobal renderGlobalIn, int index) {
        super(worldIn, renderGlobalIn, index);
    }

    public int getDisplayList(BlockRenderLayer layer, CompiledChunk compiledChunk) {
        return -1;
    }
}
