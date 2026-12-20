package dev.modding.legacyconnector.core.crossversion;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import dev.modding.legacyconnector.core.LegacyMods;
import dev.modding.legacyconnector.core.flags.Flags;

/**
 * Inter-mod messages across versions. Each legacy version keeps its own FMLInterModComms queue; a message one version's mod sends to a mod of
 * another version (a 1.12.2 add-on sending to a library mod installed for 1.7.10) went into a queue nobody read. Such a
 * message now goes to the queue of the target's version, its value converted through the modern object ({@link CrossVersion}): an NBT compound
 * or a stack arrives as the receiving version's type, strings (and 1.12.2 resource locations, as text) as strings. A 1.20.1 mod, translated in
 * place, gets it through NeoForge's own InterModComms.
 * <p>
 * The other way, a 1.20.1 mod (or any NeoForge mod) sends with NeoForge's {@code InterModComms.sendTo("<legacy mod's id>", ...)}. Legacy mods
 * are NeoForge mods under their modern ids, so the message is queued for them, but their legacy IMC phase ran during registration, long before
 * NeoForge's. At NeoForge's IMC phase ({@link #deliverModern}) those messages go to the legacy mod's own queue and the mod gets a second IMC
 * event with them, as FML delivered messages sent after its IMC phase.
 */
public final class CrossImc {
    /** A version's queue: {@code value} is a String, a modern CompoundTag or a modern ItemStack. */
    public interface Sink {
        void deliver(String modId, String key, Object value, String sender);
    }

    private record Entry(String family, Sink sink) {}

    private static final List<Entry> SINKS = new CopyOnWriteArrayList<>();

    private CrossImc() {}

    public static void register(String family, Sink sink) {
        SINKS.add(new Entry(family, sink));
    }

    /** True when {@code modId} is not a mod of {@code family} but of another legacy version, or a 1.20.1 mod: its messages go through here. */
    public static boolean elsewhere(String modId, String family) {
        if (modId == null || !CrossVersion.enabled()) return false;
        if (LegacyMods.onlyOtherVersions(modId, family)) return true;
        if (LegacyMods.byLegacyId(modId) != null) return false;
        for (String id : Flags.FORGE1201_MODS.get("").split(",")) if (!id.isEmpty() && id.equalsIgnoreCase(modId)) return true;
        return false;
    }

    /**
     * Delivers a message from {@code family} to a mod of another version.
     *
     * @param value the sender's value: a String, a legacy NBT compound, a legacy stack, or anything else (sent as its text)
     * @return true when a version took it
     */
    public static boolean forward(String family, String modId, String key, Object value, String sender) {
        CrossVersion.installAll();
        Object portable = portable(value);
        String target = null;
        for (var record : LegacyMods.all()) {
            if (!record.legacyId.equalsIgnoreCase(modId) && !record.modernId.equalsIgnoreCase(modId)) continue;
            if (LegacyMods.family(record.version).equals(LegacyMods.family(family))) continue;
            target = LegacyMods.family(record.version);
            String to = record.legacyId;
            for (Entry e : SINKS) {
                if (!e.family.equals(target)) continue;
                e.sink.deliver(to, key, portable, sender);
                return true;
            }
        }
        if (target == null) {
            // a 1.20.1 mod: NeoForge delivers it at its own IMC phase
            for (String id : Flags.FORGE1201_MODS.get("").split(",")) {
                if (id.isEmpty() || !id.equalsIgnoreCase(modId)) continue;
                Object v = portable;
                net.minecraftforge.fml.InterModComms.sendTo(sender, id, key, () -> v);
                return true;
            }
        }
        return false;
    }

    /**
     * A message from an addon ({@code LegacyImc}) to a legacy mod, delivered to its version's queue before the legacy IMC phase; works whether or
     * not cross-version sharing is enabled. {@code value} is a String, a modern CompoundTag or a modern ItemStack.
     *
     * @return true when a queue took it
     */
    public static boolean deliverFromAddon(String modId, String key, Object value, String sender) {
        if (modId == null || key == null || value == null) return false;
        CrossVersion.installAll();
        var record = LegacyMods.find(modId);
        if (record != null) {
            if (dev.modding.legacyconnector.core.LegacyLifecycle.hasFailed(record)) return false;
            String family = LegacyMods.family(record.version);
            for (Entry e : SINKS) {
                if (!e.family.equals(family)) continue;
                e.sink.deliver(record.legacyId, key, value, sender);
                return true;
            }
            return false;
        }
        for (String id : Flags.FORGE1201_MODS.get("").split(",")) {
            if (id.isEmpty() || !id.equalsIgnoreCase(modId)) continue;
            Object v = value;
            net.minecraftforge.fml.InterModComms.sendTo(sender, id, key, () -> v);
            return true;
        }
        return false;
    }

    /** NeoForge's IMC phase: messages NeoForge mods queued for legacy mods reach them (see the class comment). */
    public static void deliverModern(net.minecraftforge.fml.event.lifecycle.InterModProcessEvent event) {
        if (!CrossVersion.enabled()) return;
        event.enqueueWork(CrossImc::deliverModernNow);
    }

    private static void deliverModernNow() {
        CrossVersion.installAll();
        for (var record : LegacyMods.all()) {
            String family = LegacyMods.family(record.version);
            Sink sink = null;
            for (Entry e : SINKS) if (e.family.equals(family)) sink = e.sink;
            if (sink == null) continue; // a 1.20.1 mod reads NeoForge's queue itself
            List<net.minecraftforge.fml.InterModComms.IMCMessage> messages = new java.util.ArrayList<>(net.minecraftforge.fml.InterModComms.getMessages(record.modernId).toList());
            if (!record.legacyId.equals(record.modernId)) messages.addAll(net.minecraftforge.fml.InterModComms.getMessages(record.legacyId).toList());
            if (messages.isEmpty()) continue;
            for (var m : messages) {
                Object value;
                try {
                    value = portable(m.messageSupplier().get());
                } catch (RuntimeException | LinkageError e) {
                    LOG.warn("Legacy Connector: message {} from {} to {} could not be read", m.method(), m.senderModId(), record.legacyId, e);
                    continue;
                }
                if (value != null) sink.deliver(record.legacyId, m.method(), value, m.senderModId());
            }
            if (dev.modding.legacyconnector.core.LegacyLifecycle.hasFailed(record) && !dev.modding.legacyconnector.core.LegacyLifecycle.isPartlyLoaded(record)) continue;
            try {
                LegacyMods.platform(record.version).lateInterMod(record);
                LOG.info("Legacy Connector: {} message(s) from NeoForge mods delivered to {}", messages.size(), record.legacyId);
            } catch (Throwable t) {
                LOG.warn("Legacy Connector: {} failed handling messages from NeoForge mods", record.legacyId, t);
            }
        }
    }

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Legacy Connector");

    private static Object portable(Object value) {
        if (value == null || value instanceof String) return value;
        CrossVersion.Kind kind = CrossVersion.kindOf(value.getClass());
        if (kind != null) {
            Object modern = kind.toModern().apply(value);
            if (modern instanceof net.minecraft.nbt.CompoundTag || modern instanceof net.minecraft.world.item.ItemStack) return modern;
        }
        return value.toString();
    }
}
