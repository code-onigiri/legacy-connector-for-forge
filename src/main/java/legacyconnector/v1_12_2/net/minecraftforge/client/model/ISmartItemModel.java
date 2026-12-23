package legacyconnector.v1_12_2.net.minecraftforge.client.model;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.IBakedModel;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;

/** Forge 1.8: a baked model that answers another model per stack. 1.9 replaced it with the model's {@code ItemOverrideList}. */
public interface ISmartItemModel extends IBakedModel {
    IBakedModel handleItemState(ItemStack stack);
}
