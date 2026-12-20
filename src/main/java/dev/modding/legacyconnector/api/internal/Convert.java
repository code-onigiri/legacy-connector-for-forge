package dev.modding.legacyconnector.api.internal;

import dev.modding.legacyconnector.api.LegacyVersion;
import dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122Block;
import dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122BlockEntity;
import dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122;
import dev.modding.legacyconnector.v1_12_2.bridge.StatesBridge1122;
import dev.modding.legacyconnector.v1_12_2.bridge.WorldBridge1122;
import dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter;
import dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockEntity;
import dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge;
import java.util.Optional;
import java.util.OptionalInt;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The conversions behind {@code LegacyItems}/{@code LegacyBlocks}/{@code LegacyWorlds} for 1.7.10 and 1.12.2.
 */
public final class Convert {
    private Convert() {}

    // ------------------------------------------------------------------ items

    public static Object itemToLegacy(ItemStack modern, LegacyVersion version) {
        return switch (version) {
            case V1_7_10, V1_7_2, V1_4_7, V1_5_2, V1_6_4, V1_2_5 ->
                    modern == null ? null : legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(modern);
            case V1_12_2, V1_11_2 -> standIn1122(modern == null ? ItemStack.EMPTY : modern);
            case V1_20_1 -> modern == null ? ItemStack.EMPTY : modern;
            case VB1_7_3 -> null;
        };
    }

    static legacyconnector.v1_12_2.net.minecraft.item.ItemStack standIn1122(ItemStack modern) {
        var legacy = Stacks1122.fromModern(modern);
        if (!legacy.isEmpty() || modern.isEmpty()) return legacy;
        var item = dev.modding.legacyconnector.v1_12_2.bridge.Vanilla1122.standIn(modern.getItem());
        var out = new legacyconnector.v1_12_2.net.minecraft.item.ItemStack(item, modern.getCount(), 0);
        CompoundTag data = modern.getTag();
        if (data != null && !data.isEmpty()) {
            out.setTagCompound(new legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound(data.copy()));
        }
        return out;
    }

    public static ItemStack itemFromLegacy(Object legacy) {
        if (legacy == null) return ItemStack.EMPTY;
        if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemStack s) {
            return legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$toModern(s);
        }
        if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemStack s) {
            return Stacks1122.toModern(s);
        }
        if (legacy instanceof ItemStack s) return s;
        throw new IllegalArgumentException("Not a legacy ItemStack: " + legacy.getClass().getName());
    }

    // ------------------------------------------------------------------ blocks

    public static Optional<LegacyVersion> versionOf(BlockState state) {
        var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        var byMod = InPlaceMods.versionOfNamespace(key.getNamespace());
        if (byMod.isPresent()) return byMod;
        if (state.getBlock() instanceof LegacyBlockAdapter) return Optional.of(LegacyVersion.V1_7_10);
        if (state.getBlock() instanceof Legacy1122Block) return Optional.of(LegacyVersion.V1_12_2);
        return Optional.empty();
    }

    public static Optional<Object> blockToLegacy(BlockState state, LegacyVersion version) {
        return Optional.ofNullable(switch (version) {
            case V1_7_10, V1_7_2, V1_4_7, V1_5_2, V1_6_4, V1_2_5 -> BlockBridge.legacyBlock(state);
            case V1_12_2, V1_11_2 -> StatesBridge1122.legacyBlock(state);
            case V1_20_1 -> state.getBlock();
            case VB1_7_3 -> null;
        });
    }

    public static OptionalInt metaToLegacy(BlockState state, LegacyVersion version) {
        switch (version) {
            case V1_7_10:
            case V1_7_2:
            case V1_4_7:
            case V1_5_2:
            case V1_6_4:
            case V1_2_5:
                return OptionalInt.of(BlockBridge.legacyMeta(state));
            case V1_20_1:
            case VB1_7_3:
                return OptionalInt.empty();
            case V1_12_2:
            case V1_11_2:
            default:
                IBlockState legacy = StatesBridge1122.toLegacy(state);
                return legacy == null ? OptionalInt.empty() : OptionalInt.of(legacy.getBlock().getMetaFromState(legacy));
        }
    }

    public static Optional<Object> stateToLegacy(BlockState state) {
        if (versionOf(state).orElse(null) == LegacyVersion.V1_20_1) return Optional.of(state);
        return Optional.ofNullable(StatesBridge1122.toLegacy(state));
    }

    public static Optional<BlockState> blockFromLegacy(Object legacyBlock, int meta) {
        if (legacyBlock instanceof legacyconnector.v1_7_10.net.minecraft.block.Block b) {
            return Optional.ofNullable(BlockBridge.toModern(b, meta));
        }
        if (legacyBlock instanceof legacyconnector.v1_12_2.net.minecraft.block.Block b) {
            return Optional.ofNullable(StatesBridge1122.toModern(b.getStateFromMeta(meta)));
        }
        if (legacyBlock instanceof net.minecraft.world.level.block.Block b) {
            return Optional.of(b.defaultBlockState());
        }
        throw new IllegalArgumentException("Not a legacy Block: " + legacyBlock);
    }

    public static Optional<BlockState> stateFromLegacy(Object legacyState) {
        if (legacyState instanceof IBlockState s) return Optional.ofNullable(StatesBridge1122.toModern(s));
        if (legacyState instanceof BlockState s) return Optional.of(s);
        throw new IllegalArgumentException("Not a legacy block state: " + legacyState);
    }

    // ------------------------------------------------------------------ tiles and worlds

    public static Optional<Object> tileOf(BlockEntity be) {
        if (be instanceof LegacyBlockEntity l) return Optional.ofNullable(l.legacy());
        if (be instanceof Legacy1122BlockEntity l) return Optional.ofNullable(l.legacy());
        if (isInPlace(be)) return Optional.of(be);
        return Optional.empty();
    }

    public static Optional<LegacyVersion> tileVersion(BlockEntity be) {
        if (be instanceof LegacyBlockEntity) {
            var key = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());
            var byMod = InPlaceMods.versionOfNamespace(key.getNamespace());
            return Optional.of(byMod.orElse(LegacyVersion.V1_7_10));
        }
        if (be instanceof Legacy1122BlockEntity) return Optional.of(LegacyVersion.V1_12_2);
        if (isInPlace(be)) return Optional.of(LegacyVersion.V1_20_1);
        return Optional.empty();
    }

    public static Object worldToLegacy(Level level, LegacyVersion version) {
        return switch (version) {
            case V1_7_10, V1_7_2, V1_4_7, V1_5_2, V1_6_4, V1_2_5 ->
                    legacyconnector.v1_7_10.net.minecraft.world.World.mcc$wrap(level);
            case V1_12_2, V1_11_2 -> WorldBridge1122.wrap(level);
            case V1_20_1 -> level;
            case VB1_7_3 -> null;
        };
    }

    public static boolean isInPlace(BlockEntity be) {
        if (be == null || be instanceof LegacyBlockEntity || be instanceof Legacy1122BlockEntity) return false;
        var key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
        return key != null && InPlaceMods.isInPlaceNamespace(key.getNamespace());
    }

    // ------------------------------------------------------------------ numeric ids (unsupported in 1.7.10/1.12.2-only build)

    public static OptionalInt numericBlockId(Object legacyBlock, LegacyVersion version) {
        return OptionalInt.empty();
    }

    public static OptionalInt numericItemId(Object legacyItemOrStack, LegacyVersion version) {
        return OptionalInt.empty();
    }

    public static Optional<Object> legacyBlockById(int id, LegacyVersion version) {
        return Optional.empty();
    }

    public static Optional<Object> legacyItemById(int id, LegacyVersion version) {
        return Optional.empty();
    }
}
