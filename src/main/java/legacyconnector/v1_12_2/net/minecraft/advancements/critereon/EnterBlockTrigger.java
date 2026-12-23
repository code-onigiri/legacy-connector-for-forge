package legacyconnector.v1_12_2.net.minecraft.advancements.critereon;

import legacyconnector.v1_12_2.net.minecraft.advancements.ICriterionTrigger;
import legacyconnector.v1_12_2.net.minecraft.advancements.PlayerAdvancements;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/**
 * Vanilla's enter_block trigger. Mods fire it themselves ({@code CriteriaTriggers.ENTER_BLOCK.trigger(...)}); it fires the modern trigger, whose
 * listeners are the modern advancements. Listeners added here are the instances a mod built itself (its own test): the modern trigger's firing asks
 * them ({@link #mcc$nativeTrigger}).
 */
public class EnterBlockTrigger implements ICriterionTrigger<EnterBlockTrigger.Instance> {
    private static final ResourceLocation ID = new ResourceLocation("enter_block");
    private final LegacyListeners1122<Instance> mcc$listeners = new LegacyListeners1122<>();

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void addListener(PlayerAdvancements playerAdvancementsIn, ICriterionTrigger.Listener<Instance> listener) {
        mcc$listeners.add(playerAdvancementsIn, listener);
    }

    @Override
    public void removeListener(PlayerAdvancements playerAdvancementsIn, ICriterionTrigger.Listener<Instance> listener) {
        mcc$listeners.remove(playerAdvancementsIn, listener);
    }

    @Override
    public void removeAllListeners(PlayerAdvancements playerAdvancementsIn) {
        mcc$listeners.removeAll(playerAdvancementsIn);
    }

    /** The modern trigger fired (the player is in a block): the legacy listeners' instances are asked as 1.12 asked them. */
    public void mcc$nativeTrigger(net.minecraft.server.level.ServerPlayer player, net.minecraft.world.level.block.state.BlockState state) {
        if (mcc$listeners.isEmpty() || player == null || state == null) return;
        var legacy = dev.modding.legacyconnector.v1_12_2.bridge.StatesBridge1122.toLegacy(state);
        mcc$listeners.fire(player, instance -> instance.test(legacy));
    }

    @Override
    public Instance deserializeInstance(com.google.gson.JsonObject json, com.google.gson.JsonDeserializationContext context) {
        return (Instance) new Instance().mcc$with(json);
    }

    public void trigger(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP player, legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
        var sp = player == null ? null : player.mcc$serverPlayer();
        if (sp == null || state == null) return;
        net.minecraft.advancements.CriteriaTriggers.ENTER_BLOCK.trigger(sp, dev.modding.legacyconnector.v1_12_2.bridge.StatesBridge1122.toModern(state));
    }

    public static class Instance extends AbstractCriterionInstance {
        private legacyconnector.v1_12_2.net.minecraft.block.Block block;
        private java.util.Map<?, ?> properties;

        public Instance() {
            super(ID);
            mcc$with(null);
        }

        /** 1.12's constructor (its conditions, kept as their 1.12 JSON). */
        public Instance(legacyconnector.v1_12_2.net.minecraft.block.Block block, java.util.Map<?, ?> state) {
            super(ID);
            this.block = block;
            this.properties = state;
            mcc$with(dev.modding.legacyconnector.v1_12_2.advancement.LegacyJson1122.obj("block", block, "state", dev.modding.legacyconnector.v1_12_2.advancement.LegacyJson1122.state(state)));
        }

        /** 1.12's test: the block and its listed properties, each when given. */
        public boolean test(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
            return stateMatches(block, properties, state);
        }

        /** Whether the block state has the block and every listed property value. */
        static boolean stateMatches(legacyconnector.v1_12_2.net.minecraft.block.Block block, java.util.Map<?, ?> properties,
                legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
            if (block != null && (state == null || state.getBlock() != block)) return false;
            if (properties != null) {
                for (var e : properties.entrySet()) {
                    if (state == null || !(e.getKey() instanceof legacyconnector.v1_12_2.net.minecraft.block.properties.IProperty<?> p)
                            || !java.util.Objects.equals(state.getValue(p), e.getValue())) return false;
                }
            }
            return true;
        }
    }
}
