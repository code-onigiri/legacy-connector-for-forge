package dev.modding.legacyconnector.v1_12_2.bridge;

import com.google.common.collect.MapMaker;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTBase;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk;
import legacyconnector.v1_12_2.net.minecraftforge.common.MinecraftForge;
import legacyconnector.v1_12_2.net.minecraftforge.common.capabilities.Capability;
import legacyconnector.v1_12_2.net.minecraftforge.common.capabilities.ICapabilityProvider;
import legacyconnector.v1_12_2.net.minecraftforge.common.util.INBTSerializable;
import legacyconnector.v1_12_2.net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraftforge.event.level.ChunkDataEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import org.slf4j.LoggerFactory;

/**
 * Forge 1.12.2 chunk capabilities stored per native 1.20.1 {@link ChunkAccess}
 * and persisted via Forge 1.20.1 {@link ChunkDataEvent.Load} / {@link ChunkDataEvent.Save}.
 */
public final class ChunkCapabilities1122 {
    private static final String NBT_KEY = "legacyconnector:forge_chunk_capabilities_1122";
    private static final Map<ChunkAccess, Data> CHUNK_DATA = new MapMaker().weakKeys().makeMap();
    private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();

    private ChunkCapabilities1122() {}

    public static void register(IEventBus gameBus) {
        gameBus.addListener(ChunkCapabilities1122::onChunkDataLoad);
        gameBus.addListener(ChunkCapabilities1122::onChunkDataSave);
    }

    private static void onChunkDataLoad(ChunkDataEvent.Load event) {
        CompoundTag root = event.getData();
        if (root != null && root.contains(NBT_KEY, Tag.TAG_COMPOUND)) {
            Data data = CHUNK_DATA.computeIfAbsent(event.getChunk(), c -> new Data());
            data.saved = root.getCompound(NBT_KEY).copy();
        }
    }

    private static void onChunkDataSave(ChunkDataEvent.Save event) {
        Data data = CHUNK_DATA.get(event.getChunk());
        if (data == null) return;
        CompoundTag saved = data.save();
        if (saved != null && !saved.isEmpty()) {
            event.getData().put(NBT_KEY, saved);
        }
    }

    public static boolean listened() {
        return MinecraftForge.EVENT_BUS.mcc$hasListeners(AttachCapabilitiesEvent.class);
    }

    public static Data attach(Chunk view) {
        if (!listened()) return null;
        ChunkAccess chunk = view.mcc$access();
        Data data = chunk != null ? CHUNK_DATA.computeIfAbsent(chunk, c -> new Data()) : view.mcc$primerCapabilities(true);
        if (data == null) return null;
        data.attach(view);
        return data;
    }

    public static void adopt(Chunk generated, ChunkAccess target) {
        if (generated == null || target == null) return;
        Data data = generated.mcc$primerCapabilities(false);
        if (data != null && data.providers != null) CHUNK_DATA.put(target, data);
    }

    public static Chunk clientView(ChunkAccess chunk, Supplier<Chunk> factory) {
        return CHUNK_DATA.computeIfAbsent(chunk, c -> new Data()).clientView(factory);
    }

    private static void failed(String operation, ResourceLocation key, Throwable problem) {
        if (REPORTED.add(operation + key)) {
            LoggerFactory.getLogger("LegacyConnector/ChunkCapabilities").warn("1.12.2 chunk provider {} failed to {}", key, operation, problem);
        }
    }

    public static final class Data {
        public Data() {}

        private CompoundTag saved = new CompoundTag();
        private Map<ResourceLocation, ICapabilityProvider> providers;
        private Chunk clientView;

        private synchronized Chunk clientView(Supplier<Chunk> factory) {
            if (clientView == null) clientView = factory.get();
            return clientView;
        }

        private synchronized void attach(Chunk view) {
            if (providers != null) return;
            providers = Map.of();
            var event = new AttachCapabilitiesEvent<>(Chunk.class, view);
            MinecraftForge.EVENT_BUS.post(event);
            providers = event.getCapabilities();
            for (var entry : providers.entrySet()) {
                var tag = saved.get(entry.getKey().toString());
                if (tag == null || !(entry.getValue() instanceof INBTSerializable<?> serializable)) continue;
                try {
                    restore(serializable, NBTBase.mcc$wrap(tag.copy(), null));
                } catch (RuntimeException | LinkageError ex) {
                    failed("read", entry.getKey(), ex);
                }
            }
        }

        @SuppressWarnings("unchecked")
        private static void restore(INBTSerializable<?> provider, NBTBase tag) {
            ((INBTSerializable<NBTBase>) provider).deserializeNBT(tag);
        }

        public <T> T get(Capability<T> capability, EnumFacing side) {
            if (providers == null) return null;
            for (var entry : providers.entrySet()) {
                try {
                    T value = entry.getValue().getCapability(capability, side);
                    if (value != null) return value;
                } catch (RuntimeException | LinkageError ex) {
                    failed("query", entry.getKey(), ex);
                }
            }
            return null;
        }

        public boolean has(Capability<?> capability, EnumFacing side) {
            if (providers == null) return false;
            for (var entry : providers.entrySet()) {
                try {
                    if (entry.getValue().hasCapability(capability, side)) return true;
                } catch (RuntimeException | LinkageError ex) {
                    failed("query", entry.getKey(), ex);
                }
            }
            return false;
        }

        private synchronized CompoundTag save() {
            var tag = saved.copy();
            if (providers != null) {
                for (var entry : providers.entrySet()) {
                    if (!(entry.getValue() instanceof INBTSerializable<?> serializable)) continue;
                    try {
                        var value = serializable.serializeNBT();
                        if (value != null) tag.put(entry.getKey().toString(), value.mcc$modern().copy());
                    } catch (RuntimeException | LinkageError ex) {
                        failed("write", entry.getKey(), ex);
                    }
                }
            }
            saved = tag;
            return tag.isEmpty() ? null : tag;
        }
    }
}
