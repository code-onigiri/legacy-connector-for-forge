package dev.modding.legacyconnector.core.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.Unpooled;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import legacyconnector.v1_7_10.net.minecraft.nbt.CompressedStreamTools;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTSizeTracker;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.network.PacketBuffer;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** Tags out of packets have the old versions' size limit; ordinary ones, also large ones of many small entries, are read whole. */
class PeerNbtTest {
    private static byte[] gzip(CompoundTag tag) throws IOException {
        var out = new ByteArrayOutputStream();
        NbtIo.writeCompressed(tag, out);
        return out.toByteArray();
    }

    /** About {@code bytes} of data that packs into a few kilobytes. */
    private static CompoundTag zeros(int bytes) {
        CompoundTag tag = new CompoundTag();
        tag.putByteArray("d", new byte[bytes]);
        return tag;
    }

    /** An inventory-like tag: many compounds of small entries, half a megabyte uncompressed. */
    private static CompoundTag stacks() {
        ListTag items = new ListTag();
        for (int i = 0; i < 15000; i++) {
            CompoundTag s = new CompoundTag();
            s.putByte("Slot", (byte) 1);
            s.putShort("id", (short) 5);
            s.putByte("Count", (byte) 64);
            s.putShort("Damage", (short) 0);
            items.add(s);
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Items", items);
        return tag;
    }

    private static PacketBuffer packet(CompoundTag tag) throws IOException {
        byte[] data = gzip(tag);
        assertTrue(data.length < 32767, "fits a packet");
        var buf = new PacketBuffer(Unpooled.buffer());
        buf.writeShort(data.length);
        buf.writeBytes(data);
        return buf;
    }


    @Test
    void ordinaryPacketTagsAreRead() throws IOException {
        for (CompoundTag tag : new CompoundTag[] {new CompoundTag(), zeros(1_900_000), stacks()}) {
            assertEquals(tag, packet(tag).readNBTTagCompoundFromBuffer().mcc$modern());
        }
    }

    @Test
    void aPacketTagOverTheLimitIsRefused() throws IOException {
        CompoundTag tag = zeros(20_000_000);
        assertThrows(RuntimeException.class, () -> packet(tag).readNBTTagCompoundFromBuffer());
    }

    @Test
    void theTrackerOfTheCallerDecides() throws IOException {
        CompoundTag tag = zeros(3_000_000);
        byte[] zipped = gzip(tag);
        assertEquals(tag, CompressedStreamTools.decompress(zipped, NBTSizeTracker.INFINITE).mcc$modern());
        assertEquals(tag, CompressedStreamTools.decompress(zipped, new NBTSizeTracker(4_000_000L)).mcc$modern());
        assertEquals(tag, CompressedStreamTools.decompress(zipped, null).mcc$modern());
        assertThrows(RuntimeException.class, () -> CompressedStreamTools.decompress(zipped, new NBTSizeTracker(2097152L)));
        var plain = new ByteArrayOutputStream();
        NbtIo.write(tag, new DataOutputStream(plain));
        assertEquals(tag, CompressedStreamTools.read(new DataInputStream(new ByteArrayInputStream(plain.toByteArray())), NBTSizeTracker.INFINITE).mcc$modern());
        assertThrows(RuntimeException.class,
                () -> CompressedStreamTools.read(new DataInputStream(new ByteArrayInputStream(plain.toByteArray())), new NBTSizeTracker(2097152L)));
        assertThrows(RuntimeException.class,
                () -> CompressedStreamTools.func_152456_a(new DataInputStream(new ByteArrayInputStream(plain.toByteArray())), new NBTSizeTracker(2097152L)));
    }

    /** Files have no limit. */
    @Test
    void aStreamWithoutATrackerIsReadWhole() throws IOException {
        CompoundTag tag = zeros(20_000_000);
        assertEquals(tag, CompressedStreamTools.readCompressed(new ByteArrayInputStream(gzip(tag))).mcc$modern());
        assertEquals(new NBTTagCompound(tag).mcc$modern(), CompressedStreamTools.decompress(gzip(tag)).mcc$modern());
    }

}
