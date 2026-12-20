package dev.modding.legacyconnector.api;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * Sends inter-mod messages to legacy mods (added in API 0.4): what {@code FMLInterModComms.sendMessage(modId, key, value)} does for a
 * mod of the same version, from an addon. Handed to {@link LegacyAddon#onLegacyInterMod} (phase {@link LegacyPhase#INTER_MOD}); the
 * messages arrive in the target mod's IMC event of its own version (1.4.7 to 1.7.10, 1.12.2), after every legacy mod's init and before any
 * postInit. A Forge 1.20.1 target gets a NeoForge {@code InterModComms} message.
 *
 * <p>NBT values arrive as the target version's {@code NBTTagCompound} and stacks as its {@code ItemStack}; the message's sender is the id
 * {@code "legacyconnector"}. The target is a legacy mod id as the mod declares it ({@code "ThermalExpansion"}, {@code "TConstruct"}) or its
 * NeoForge id. Beta 1.7.3 and 1.2.5 mods have no inter-mod messages; no message reaches them.
 */
public interface LegacyImc {
    /** @return true if the message was queued for a loaded legacy mod; false for an unknown or failed target, or after the phase ended */
    boolean send(String targetLegacyModId, String key, String stringValue);

    /** As {@link #send(String, String, String)} with an NBT compound (copied). */
    boolean send(String targetLegacyModId, String key, CompoundTag nbt);

    /** As {@link #send(String, String, String)} with a stack (copied). */
    boolean send(String targetLegacyModId, String key, ItemStack stack);
}
