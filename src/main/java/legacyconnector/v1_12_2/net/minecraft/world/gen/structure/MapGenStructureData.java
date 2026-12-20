package legacyconnector.v1_12_2.net.minecraft.world.gen.structure;

import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_12_2.net.minecraft.world.storage.WorldSavedData;

/**
 * 1.12.2 saved structure starts of one structure generator, keyed "[chunkX,chunkZ]". One object per world and structure, written by every
 * generator of the world (generation threads) and saved by the server: its methods hold the object's lock, and the save writes a copy.
 */
public class MapGenStructureData extends WorldSavedData {
    private NBTTagCompound tagCompound = new NBTTagCompound();

    public MapGenStructureData(String name) {
        super(name);
    }

    @Override
    public synchronized void readFromNBT(NBTTagCompound nbt) {
        this.tagCompound = nbt.getCompoundTag("Features");
    }

    @Override
    public synchronized NBTTagCompound writeToNBT(NBTTagCompound compound) {
        compound.setTag("Features", this.tagCompound.copy());
        return compound;
    }

    public synchronized void writeInstance(NBTTagCompound tag, int chunkX, int chunkZ) {
        this.tagCompound.setTag(formatChunkCoords(chunkX, chunkZ), tag);
    }

    public static String formatChunkCoords(int chunkX, int chunkZ) {
        return "[" + chunkX + "," + chunkZ + "]";
    }

    /** The live compound: read it holding this object's lock. */
    public synchronized NBTTagCompound getTagCompound() {
        return this.tagCompound;
    }
}
