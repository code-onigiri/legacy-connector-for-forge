package legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model;

import java.util.List;
import javax.vecmath.Matrix4f;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureAtlasSprite;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import org.apache.commons.lang3.tuple.Pair;

/**
 * A baked model. Models the game made are seen through {@link dev.modding.legacyconnector.v1_12_2.client.Models1122} (their quads
 * converted to the legacy layout); a mod's own implementation that replaces a model in ModelBakeEvent is drawn through a modern model
 * that asks it for quads.
 */
public interface IBakedModel {
    default List<BakedQuad> getQuads(IBlockState state, EnumFacing side, long rand) {
        return legacyconnector.v1_12_2.net.minecraftforge.client.model.Models18.quads(this, state, side, rand);
    }

    /** 1.8's culled quads of a side ({@link #getQuads} since 1.9). */
    default List<BakedQuad> getFaceQuads(EnumFacing side) {
        return legacyconnector.v1_12_2.net.minecraftforge.client.model.Models18.has(getClass()) ? java.util.Collections.emptyList() : getQuads(null, side, 0L);
    }

    /** 1.8's quads no side culls ({@link #getQuads} with a null side since 1.9). */
    default List<BakedQuad> getGeneralQuads() {
        return legacyconnector.v1_12_2.net.minecraftforge.client.model.Models18.has(getClass()) ? java.util.Collections.emptyList() : getQuads(null, null, 0L);
    }

    /** Forge 1.8's {@code IFlexibleBakedModel.getFormat()}: the vertex format of the quads. */
    default legacyconnector.v1_12_2.net.minecraft.client.renderer.vertex.VertexFormat getFormat() {
        return legacyconnector.v1_12_2.net.minecraft.client.renderer.vertex.DefaultVertexFormats.ITEM;
    }

    boolean isAmbientOcclusion();

    boolean isGui3d();

    boolean isBuiltInRenderer();

    TextureAtlasSprite getParticleTexture();

    @Deprecated
    default ItemCameraTransforms getItemCameraTransforms() {
        return ItemCameraTransforms.DEFAULT;
    }

    default ItemOverrideList getOverrides() {
        return legacyconnector.v1_12_2.net.minecraftforge.client.model.Models18.overrides(this);
    }

    default boolean isAmbientOcclusion(IBlockState state) {
        return isAmbientOcclusion();
    }

    /** The model to draw for a display type and the matrix to apply (null: none), from the deprecated camera transforms by default. */
    default Pair<? extends IBakedModel, Matrix4f> handlePerspective(ItemCameraTransforms.TransformType cameraTransformType) {
        return legacyconnector.v1_12_2.net.minecraftforge.client.ForgeHooksClient.handlePerspective(this, cameraTransformType);
    }
}
