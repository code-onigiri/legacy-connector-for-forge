package legacyconnector.v1_12_2.mezz.jei.api;

/** JEI 3 (Minecraft 1.9 to 1.10.2) API: items told apart by their NBT, {@link ISubtypeRegistry} under its first name. Legacy plugins run on the modern JEI through dev.modding.legacyconnector.compat.jei.Jei1122Bridge. */
public interface INbtRegistry {
    void useNbtForSubtypes(legacyconnector.v1_12_2.net.minecraft.item.Item... items);
    void registerNbtInterpreter(legacyconnector.v1_12_2.net.minecraft.item.Item item, INbtInterpreter nbtInterpreter);
    String getSubtypeInfoFromNbt(legacyconnector.v1_12_2.net.minecraft.item.ItemStack itemStack);

    interface INbtInterpreter {
        String getSubtypeInfoFromNbt(legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound nbtTagCompound);
    }
}
