package legacyconnector.v1_12_2.net.minecraft.client.renderer.chunk;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.RenderGlobal;
import legacyconnector.v1_12_2.net.minecraft.world.World;

/** 1.12.2's maker of display list render chunks. */
public class ListChunkFactory implements IRenderChunkFactory {
    @Override
    public RenderChunk create(World worldIn, RenderGlobal globalRenderer, int index) {
        return new ListedRenderChunk(worldIn, globalRenderer, index);
    }
}
