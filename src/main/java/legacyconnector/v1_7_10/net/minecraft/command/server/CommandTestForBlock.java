package legacyconnector.v1_7_10.net.minecraft.command.server;

import legacyconnector.v1_7_10.net.minecraft.nbt.NBTBase;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;

/**
 * {@code /testforblock <x> <y> <z> <block> [data] [tag]}. The command itself is gone since 1.13 ({@code /execute if block}), so running it reports an
 * unknown command; mods use its tag comparison.
 */
public class CommandTestForBlock extends ServerCommandDelegate {
    public CommandTestForBlock() {
        super("testforblock", 2);
    }

    /** Whether {@code actual} holds everything {@code wanted} asks for: compounds may hold more, any other tag (lists too) must be equal. */
    public static boolean func_147181_a(NBTBase wanted, NBTBase actual) {
        if (wanted == null || wanted == actual) return true;
        if (actual == null || wanted.getId() != actual.getId()) return false;
        if (!(wanted instanceof NBTTagCompound pattern)) return wanted.equals(actual);
        NBTTagCompound tag = (NBTTagCompound) actual;
        for (Object key : pattern.getKeySet()) {
            if (!func_147181_a(pattern.getTag((String) key), tag.getTag((String) key))) return false;
        }
        return true;
    }
}
