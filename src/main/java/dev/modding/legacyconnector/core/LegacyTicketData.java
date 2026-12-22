package dev.modding.legacyconnector.core;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** DimensionDataStorage caches one SavedData instance per name, shared by both Forge shims. */
public final class LegacyTicketData extends SavedData {
    private final CompoundTag pending;
    private final Map<String, Supplier<ListTag>> writers = new HashMap<>();

    public static LegacyTicketData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(LegacyTicketData::new, () -> new LegacyTicketData(new CompoundTag()),
                "legacyconnector_forced_chunk_tickets");
    }

    LegacyTicketData(CompoundTag data) {
        pending = data;
        // Only 1.7 wrote the native flag. Older 1.7 saves lack it too, so check the owning mod before migrating.
        if (data.contains("tickets")) {
            ListTag old = data.getList("tickets", 10);
            data.remove("tickets");
            for (int i = 0; i < old.size(); i++) {
                CompoundTag ticket = old.getCompound(i);
                String version = !data.contains("native") && LegacyMods.byLegacyId(ticket.getString("mod"), "1.12.2") != null
                        ? "1.12.2" : "1.7.10";
                if (!data.contains(version)) data.put(version, new ListTag());
                data.getList(version, 10).add(ticket);
            }
            setDirty();
        }
    }

    public boolean usesVanillaForcing() {
        return !pending.getBoolean("native");
    }

    public LegacyTicketData register(String version, Supplier<ListTag> writer) {
        writers.put(version, writer);
        return this;
    }

    public ListTag restore(String version) {
        ListTag saved = pending.getList(version, 10);
        pending.remove(version);
        return saved;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        // A version that has not registered yet must not lose its saved tickets.
        tag.merge(pending);
        writers.forEach((version, writer) -> tag.put(version, writer.get()));
        if (writers.containsKey("1.7.10")) tag.putBoolean("native", true);
        return tag;
    }
}
