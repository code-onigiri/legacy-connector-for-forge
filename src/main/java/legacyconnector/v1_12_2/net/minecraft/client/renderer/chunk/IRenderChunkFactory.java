package legacyconnector.v1_12_2.net.minecraft.client.renderer.chunk;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.RenderGlobal;
import legacyconnector.v1_12_2.net.minecraft.world.World;

/** 1.12.2's maker of render chunks (vertex buffer or display list chunks). */
public interface IRenderChunkFactory {
    RenderChunk create(World worldIn, RenderGlobal globalRenderer, int index);
}
