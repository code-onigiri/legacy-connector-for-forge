package legacyconnector.v1_12_2.net.minecraft.client.renderer.chunk;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.RenderGlobal;
import legacyconnector.v1_12_2.net.minecraft.world.World;

/** 1.12.2's maker of vertex buffer render chunks. */
public class VboChunkFactory implements IRenderChunkFactory {
    @Override
    public RenderChunk create(World worldIn, RenderGlobal globalRenderer, int index) {
        return new RenderChunk(worldIn, globalRenderer, index);
    }
}
