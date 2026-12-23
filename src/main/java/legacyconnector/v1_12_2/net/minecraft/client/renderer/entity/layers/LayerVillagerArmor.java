package legacyconnector.v1_12_2.net.minecraft.client.renderer.entity.layers;

import legacyconnector.v1_12_2.net.minecraft.client.model.ModelZombieVillager;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.entity.RenderLivingBase;

/** 1.12.2 armour layer of zombie villagers: the armour on their own model, whose head is higher. */
public class LayerVillagerArmor extends LayerBipedArmor {
    public LayerVillagerArmor(RenderLivingBase<?> rendererIn) {
        super(rendererIn);
    }

    @Override
    protected void initArmor() {
        this.modelLeggings = new ModelZombieVillager(0.5F, 0.0F, true);
        this.modelArmor = new ModelZombieVillager(1.0F, 0.0F, true);
    }
}
