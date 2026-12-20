package dev.modding.legacyconnector.core.emulation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Loot of legacy emulation mode ({@link LegacyEmulation}): an ore ({@code c:ores}, any mod) whose drops hold raw materials drops one of
 * itself in their place, and the game's copper items leave every loot table. Does nothing when those switches are off.
 */
public final class LegacyEmulationLoot extends LootModifier {
    public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> REGISTER =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, "legacyconnector");
    public static final Codec<LegacyEmulationLoot> CODEC = RecordCodecBuilder.create(inst -> codecStart(inst).apply(inst, LegacyEmulationLoot::new));
    public static final RegistryObject<Codec<LegacyEmulationLoot>> SERIALIZER =
            REGISTER.register("legacy_emulation", () -> CODEC);
    public static final String MODIFIER_JSON = "{\"type\":\"legacyconnector:legacy_emulation\",\"conditions\":[]}";

    public LegacyEmulationLoot(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (LegacyEmulation.NO_RAW_ORES) {
            BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
            if (state != null && state.is(Tags.Blocks.ORES)) {
                Item self = state.getBlock().asItem();
                if (self != Items.AIR && loot.removeIf(LegacyEmulation::isRawOre)) loot.add(new ItemStack(self));
            }
        }
        if (LegacyEmulation.NO_COPPER) loot.removeIf(s -> LegacyEmulation.isVanillaCopper(s.getItem()));
        return loot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
