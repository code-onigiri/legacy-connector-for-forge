package legacyconnector.v1_7_10.net.minecraft.nbt;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import dev.modding.legacyconnector.core.network.PeerNbt;

/** NBT file/stream IO (the format did not change between 1.7.10 and 1.21). */
public class CompressedStreamTools {
    public static NBTTagCompound readCompressed(InputStream in) throws IOException {
        return new NBTTagCompound(NbtIo.readCompressed(in));
    }

    public static void writeCompressed(NBTTagCompound tag, OutputStream out) throws IOException {
        NbtIo.writeCompressed(tag.mcc$modern(), out);
    }

    public static byte[] compress(NBTTagCompound tag) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeCompressed(tag, out);
        return out.toByteArray();
    }

    public static NBTTagCompound decompress(byte[] data) throws IOException {
        return readCompressed(new ByteArrayInputStream(data));
    }

    public static NBTTagCompound read(DataInput in) throws IOException {
        return new NBTTagCompound(NbtIo.read(in));
    }

    public static void write(NBTTagCompound tag, DataOutput out) throws IOException {
        NbtIo.write(tag.mcc$modern(), out);
    }

    /** Legacy network codecs reflect these two helpers to transfer non-compound roots too. */
    private static void writeTag(NBTBase tag, DataOutput out) throws IOException {
        NbtIo.writeUnnamedTag(tag.mcc$modern(), out);
    }

    private static NBTBase func_152455_a(DataInput in, int depth, NBTSizeTracker tracker) throws IOException {
        int id = in.readUnsignedByte();
        tracker.addSpaceRead(8);
        if (id == 0) return new NBTTagEnd();
        NBTSizeTracker.readUTF(tracker, in.readUTF());
        var budget = new NbtAccounter(Long.MAX_VALUE) {
            @Override public void accountBytes(long bytes) {
                tracker.addSpaceRead(bytes * 8);
            }
        };
        return NBTBase.mcc$wrap(net.minecraft.nbt.TagTypes.getType(id).load(in, depth, budget), null);
    }

    public static NBTTagCompound read(File file) throws IOException {
        if (!file.exists()) return null;
        try (InputStream raw = new java.io.BufferedInputStream(new FileInputStream(file))) {
            raw.mark(2);
            int b0 = raw.read(), b1 = raw.read();
            raw.reset();
            if (b0 == 0x1f && b1 == 0x8b) return readCompressed(raw);
            return read((DataInput) new java.io.DataInputStream(raw));
        }
    }

    public static void safeWrite(NBTTagCompound tag, File file) throws IOException {
        File tmp = new File(file.getAbsolutePath() + "_tmp");
        if (tmp.exists()) tmp.delete();
        write(tag, tmp);
        if (file.exists()) file.delete();
        if (file.exists()) throw new IOException("Failed to delete " + file);
        tmp.renameTo(file);
    }

    public static NBTTagCompound decompress(byte[] data, NBTSizeTracker tracker) throws IOException {
        if (tracker == null) return decompress(data);
        return new NBTTagCompound(PeerNbt.readCompressed(data, bytes -> tracker.func_152450_a(bytes * 8L), tracker.mcc$max()));
    }

    /** The bytes read are charged to the tracker, which refuses a tag over its limit. */
    public static NBTTagCompound read(DataInput in, NBTSizeTracker tracker) throws IOException {
        if (tracker == null) return read(in);
        return new NBTTagCompound(PeerNbt.read(in, bytes -> tracker.func_152450_a(bytes * 8L), tracker.mcc$max()));
    }

    /** 1.7.10's MCP mappings never named this one, so mods call it by its SRG name (DragonAPI's NBT files). */
    public static NBTTagCompound func_152456_a(DataInput in, NBTSizeTracker tracker) throws IOException {
        return read(in, tracker);
    }

    public static NBTTagCompound readFromFile(File file, NBTSizeTracker tracker) throws IOException {
        return read(file);
    }

    public static NBTTagCompound read(java.io.DataInputStream in) throws IOException {
        return read((DataInput) in);
    }

    public static void write(NBTTagCompound tag, File file) throws IOException {
        try (java.io.DataOutputStream out = new java.io.DataOutputStream(new FileOutputStream(file))) {
            write(tag, (DataOutput) out);
        }
    }
}
