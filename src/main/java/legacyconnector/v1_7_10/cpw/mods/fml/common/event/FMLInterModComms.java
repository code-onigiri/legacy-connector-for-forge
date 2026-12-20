package legacyconnector.v1_7_10.cpw.mods.fml.common.event;

import legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_7_10.cpw.mods.fml.common.Loader;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import dev.modding.legacyconnector.v1_7_10.LegacyModContainer1710;

/** Inter-mod messages between legacy mods, delivered at the IMC phase (after init, before postInit). */
public class FMLInterModComms {
    private static final Map<String, List<IMCMessage>> QUEUE = new ConcurrentHashMap<>();

    public static boolean sendMessage(String modId, String key, NBTTagCompound value) {
        return enqueue(modId, new IMCMessage(key, value));
    }

    public static boolean sendMessage(String modId, String key, ItemStack value) {
        return enqueue(modId, new IMCMessage(key, value));
    }

    public static boolean sendMessage(String modId, String key, String value) {
        return enqueue(modId, new IMCMessage(key, value));
    }

    public static void sendRuntimeMessage(Object sourceMod, String modId, String key, String value) {
        enqueue(modId, new IMCMessage(key, value));
    }

    public static void sendRuntimeMessage(Object sourceMod, String modId, String key, NBTTagCompound value) {
        enqueue(modId, new IMCMessage(key, value));
    }

    public static void sendRuntimeMessage(Object sourceMod, String modId, String key, ItemStack value) {
        enqueue(modId, new IMCMessage(key, value));
    }

    public static boolean sendFunctionMessage(String modId, String key, String functionClassName) {
        return enqueue(modId, new IMCMessage(key, functionClassName));
    }

    private static boolean enqueue(String modId, IMCMessage message) {
        var active = LegacyModContainer1710.active();
        return enqueue(modId, message, active == null ? "unknown" : active.getModId());
    }

    /*
     * FML's own internals, under FML's names and signatures: mod APIs (the MineFactory Reloaded API copy that many mods bundle, among others)
     * reach them by reflection to send a message whose value is any object, not only a String, tag or stack.
     */

    /** FML: {@code private static boolean enqueueStartupMessage(String modTarget, IMCMessage message)}. */
    private static boolean enqueueStartupMessage(String modTarget, IMCMessage message) {
        return enqueue(modTarget, message);
    }

    /** FML: {@code private static void enqueueMessage(Object sourceMod, String modTarget, IMCMessage message)}; the source is a container, a mod instance or a mod id. */
    private static void enqueueMessage(Object sourceMod, String modTarget, IMCMessage message) {
        enqueue(modTarget, message, senderOf(sourceMod));
    }

    private static String senderOf(Object sourceMod) {
        if (sourceMod instanceof ModContainer c) return c.getModId();
        if (sourceMod instanceof String id) return id;
        try {
            var found = legacyconnector.v1_7_10.cpw.mods.fml.common.FMLCommonHandler.instance().findContainerFor(sourceMod);
            if (found != null) return found.getModId();
        } catch (RuntimeException ex) {
            // the active mod below
        }
        var active = LegacyModContainer1710.active();
        return active == null ? "unknown" : active.getModId();
    }

    private static boolean enqueue(String modId, IMCMessage message, String sender) {
        if (modId == null || message == null) return false;
        // a mod of another legacy version (or a 1.20.1 mod) reads its own version's queue
        if (dev.modding.legacyconnector.core.crossversion.CrossImc.elsewhere(modId, "1.7.10"))
            return dev.modding.legacyconnector.core.crossversion.CrossImc.forward("1.7.10", modId, message.key, message.value, sender);
        if (!Loader.isModLoaded(modId)) return false;
        message.sender = sender;
        QUEUE.computeIfAbsent(modId.toLowerCase(java.util.Locale.ROOT), k -> new ArrayList<>()).add(message);
        return true;
    }

    public static com.google.common.collect.ImmutableList<IMCMessage> fetchRuntimeMessages(Object forMod) {
        var c = legacyconnector.v1_7_10.cpw.mods.fml.common.FMLCommonHandler.instance().findContainerFor(forMod);
        if (c == null) return com.google.common.collect.ImmutableList.of();
        List<IMCMessage> list = QUEUE.remove(c.getModId().toLowerCase(java.util.Locale.ROOT));
        return list == null ? com.google.common.collect.ImmutableList.of() : com.google.common.collect.ImmutableList.copyOf(list);
    }

    /** A message a mod of another legacy version sent to {@code modId} (see CrossImc): a String, a modern CompoundTag or a modern ItemStack. */
    public static void mcc$receive(String modId, String key, Object value, String sender) {
        Object v = value;
        if (value instanceof net.minecraft.nbt.CompoundTag tag) v = new NBTTagCompound(tag);
        else if (value instanceof net.minecraft.world.item.ItemStack stack) v = ItemStack.mcc$wrap(stack);
        if (v == null) return;
        IMCMessage message = new IMCMessage(key, v);
        message.sender = sender;
        QUEUE.computeIfAbsent(modId.toLowerCase(java.util.Locale.ROOT), k -> new ArrayList<>()).add(message);
    }

    /** The messages waiting for a mod (a copy; nothing is taken). */
    public static List<IMCMessage> mcc$pending(String legacyId) {
        List<IMCMessage> list = QUEUE.get(legacyId.toLowerCase(java.util.Locale.ROOT));
        return list == null ? List.of() : List.copyOf(list);
    }

    public static List<IMCMessage> mcc$drain(String legacyId) {
        List<IMCMessage> list = QUEUE.remove(legacyId.toLowerCase(java.util.Locale.ROOT));
        return list == null ? new ArrayList<>() : list;
    }

    public static class IMCEvent extends FMLEvent {
        private final List<IMCMessage> messages;

        public IMCEvent(List<IMCMessage> messages) {
            this.messages = messages;
        }

        public com.google.common.collect.ImmutableList<IMCMessage> getMessages() {
            return com.google.common.collect.ImmutableList.copyOf(messages);
        }
    }

    public static final class IMCMessage {
        public final String key;
        private final Object value;
        private String sender;

        IMCMessage(String key, Object value) {
            this.key = key;
            this.value = value;
        }

        /** FML: {@code private void setSender(ModContainer)}. */
        private void setSender(ModContainer activeModContainer) {
            this.sender = activeModContainer == null ? null : activeModContainer.getModId();
        }

        public String getSender() {
            return sender;
        }

        public String getStringValue() {
            return (String) value;
        }

        public NBTTagCompound getNBTValue() {
            return (NBTTagCompound) value;
        }

        public ItemStack getItemStackValue() {
            return (ItemStack) value;
        }

        public Class<?> getMessageType() {
            return value.getClass();
        }

        public boolean isStringMessage() {
            return value instanceof String;
        }

        public boolean isNBTMessage() {
            return value instanceof NBTTagCompound;
        }

        public boolean isItemStackMessage() {
            return value instanceof ItemStack;
        }
    }
}
