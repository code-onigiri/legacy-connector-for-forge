package legacyconnector.v1_12_2.net.minecraftforge.client.model;

import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.BakedQuad;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.IBakedModel;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureAtlasSprite;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.vertex.VertexFormat;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;

/**
 * Forge 1.8: a baked model with a vertex format. Mods' uses of the interface itself mean {@link IBakedModel} (class-renames.tsv: 1.9 merged them),
 * only its wrapper class is reached under this name.
 */
public interface IFlexibleBakedModel extends IBakedModel {
    /** A vanilla model given a format. */
    class Wrapper implements IFlexibleBakedModel {
        private final IBakedModel parent;
        private final VertexFormat format;

        public Wrapper(IBakedModel parent, VertexFormat format) {
            this.parent = parent;
            this.format = format;
        }

        @Override
        public List<BakedQuad> getFaceQuads(EnumFacing side) {
            return parent.getFaceQuads(side);
        }

        @Override
        public List<BakedQuad> getGeneralQuads() {
            return parent.getGeneralQuads();
        }

        @Override
        public boolean isAmbientOcclusion() {
            return parent.isAmbientOcclusion();
        }

        @Override
        public boolean isGui3d() {
            return parent.isGui3d();
        }

        @Override
        public boolean isBuiltInRenderer() {
            return parent.isBuiltInRenderer();
        }

        @Override
        public TextureAtlasSprite getParticleTexture() {
            return parent.getParticleTexture();
        }

        @Override
        @Deprecated
        public ItemCameraTransforms getItemCameraTransforms() {
            return parent.getItemCameraTransforms();
        }

        @Override
        public VertexFormat getFormat() {
            return format;
        }
    }
}
