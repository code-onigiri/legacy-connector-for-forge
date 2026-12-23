package legacyconnector.v1_12_2.net.minecraftforge.client.model;

import com.google.common.collect.ImmutableList;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.BakedQuad;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.IBakedModel;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ItemOverrideList;
import legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.world.World;

/**
 * Baked models written against Forge 1.8, asked through 1.12's methods. 1.8's {@code IBakedModel} had {@code getFaceQuads} and {@code getGeneralQuads},
 * and a model that depends on the block state or stack was an {@link ISmartBlockModel} / {@link ISmartItemModel}. The 1.12 form's default asks the older
 * form when the model's class has it, and the older form's default asks 1.12's. Guava's types in {@code IModel.bake} and {@code IModelState.apply}
 * (until 1.11.2) are the loader's work (forward/1.11.2/bridge-methods.tsv).
 */
public final class Models18 {
    /** Whether a class implements 1.8's quad methods itself. */
    private static final ClassValue<Boolean> QUADS = overrides(IBakedModel.class, "getGeneralQuads");

    private Models18() {}

    private static ClassValue<Boolean> overrides(Class<?> base, String method, Class<?>... parameters) {
        return new ClassValue<>() {
            @Override
            protected Boolean computeValue(Class<?> type) {
                try {
                    return type.getMethod(method, parameters).getDeclaringClass() != base;
                } catch (NoSuchMethodException | RuntimeException | LinkageError e) {
                    return false;
                }
            }
        };
    }

    public static boolean has(Class<?> type) {
        return QUADS.get(type);
    }

    /** What 1.8's block renderer drew: a smart model's answer for the state, then the quads of the side (null: those no side culls). */
    public static List<BakedQuad> quads(IBakedModel model, IBlockState state, EnumFacing side, long rand) {
        if (state != null && model instanceof ISmartBlockModel smart) {
            IBakedModel chosen = smart.handleBlockState(state);
            if (chosen != null && chosen != model) return plain(chosen, state, side, rand);
        }
        return plain(model, null, side, rand);
    }

    private static List<BakedQuad> plain(IBakedModel model, IBlockState state, EnumFacing side, long rand) {
        if (!has(model.getClass())) return state == null ? List.of() : model.getQuads(state, side, rand);
        List<BakedQuad> quads = side == null ? model.getGeneralQuads() : model.getFaceQuads(side);
        return quads == null ? List.of() : quads;
    }

    /** A 1.8 smart item model as 1.12's override list. */
    public static ItemOverrideList overrides(IBakedModel model) {
        if (!(model instanceof ISmartItemModel)) return ItemOverrideList.NONE;
        return new ItemOverrideList(ImmutableList.of()) {
            @Override
            public IBakedModel handleItemState(IBakedModel original, ItemStack stack, World world, EntityLivingBase entity) {
                IBakedModel chosen = original instanceof ISmartItemModel smart ? smart.handleItemState(stack) : original;
                return chosen == null ? original : chosen;
            }
        };
    }
}
