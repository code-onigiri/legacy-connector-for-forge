package legacyconnector.v1_12_2.net.minecraftforge.client.model;

import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.IBakedModel;

/** Forge 1.8: a baked model that answers another model per (extended) block state. 1.9 passes the state to {@link IBakedModel#getQuads}. */
public interface ISmartBlockModel extends IBakedModel {
    IBakedModel handleBlockState(IBlockState state);
}
