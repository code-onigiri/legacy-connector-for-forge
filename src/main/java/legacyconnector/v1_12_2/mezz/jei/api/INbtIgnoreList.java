package legacyconnector.v1_12_2.mezz.jei.api;

/**
 * JEI 2 and 3 (Minecraft 1.8.9 to 1.10.2) API: NBT tags that do not make an item another entry of the list. JEI 4 and later tell items apart by NBT only
 * where a plugin asks for it, so there is nothing to ignore; the calls are accepted. Legacy plugins run on the modern JEI through dev.modding.legacyconnector.compat.jei.Jei1122Bridge.
 */
public interface INbtIgnoreList {
    default void ignoreNbtTagNames(legacyconnector.v1_12_2.net.minecraft.item.Item item, String... nbtTagNames) {}
    default void ignoreNbtTagNames(String... nbtTagNames) {}
    default legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound getNbt(legacyconnector.v1_12_2.net.minecraft.item.ItemStack itemStack) {
        return itemStack == null ? null : itemStack.getTagCompound();
    }
    default boolean isNbtTagIgnored(String nbtTagName) {
        return false;
    }
    default java.util.Set<String> getIgnoredNbtTags(java.util.Set<String> nbtTagNames) {
        return java.util.Set.of();
    }
}
