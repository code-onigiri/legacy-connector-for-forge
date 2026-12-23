package dev.modding.legacyconnector.compat.jdk;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InvalidClassException;
import java.io.ObjectInputFilter;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The size limits of hosted code's Java deserialization. */
class LegacyDeserializationLimitsTest {
    @BeforeEach
    void enforce() {
        LegacyDeserialization.forcedMode = LegacyDeserialization.Mode.ENFORCE;
    }

    @AfterEach
    void reset() {
        LegacyDeserialization.forcedMode = null;
    }

    private static byte[] write(Object o) throws IOException {
        var out = new ByteArrayOutputStream();
        try (var s = new ObjectOutputStream(out)) {
            s.writeObject(o);
        }
        return out.toByteArray();
    }

    private static Object read(byte[] data) throws IOException, ClassNotFoundException {
        try (var s = LegacyDeserialization.objectInputStream(new ByteArrayInputStream(data))) {
            return s.readObject();
        }
    }

    private static List<Object> nested(int depth) {
        List<Object> list = new ArrayList<>();
        for (int i = 0; i < depth; i++) list = new ArrayList<>(List.of(list));
        return list;
    }

    @Test
    void ordinaryDataPasses() throws Exception {
        assertArrayEquals(new int[2_000_000], (int[]) read(write(new int[2_000_000])));
        List<Integer> many = new ArrayList<>();
        for (int i = 0; i < 200_000; i++) many.add(i);
        assertEquals(many, read(write(many)));
        assertEquals(nested(200), read(write(nested(200))));
    }

    @Test
    void aLengthTheStreamDoesNotHoldMakesNoArray() throws Exception {
        byte[] data = write(new long[0]);
        // the length is the last four bytes: 100 million longs
        data[data.length - 4] = 5;
        data[data.length - 3] = (byte) 0xF5;
        assertThrows(InvalidClassException.class, () -> read(data));
    }

    @Test
    void deepNestingIsRefused() throws Exception {
        byte[][] out = new byte[1][];
        Throwable[] refused = new Throwable[1];
        // a stack large enough to write and to read it up to the limit, whatever the test thread's is
        Thread writer = new Thread(null, () -> {
            try {
                out[0] = write(nested(600));
                refused[0] = assertThrows(InvalidClassException.class, () -> read(out[0]));
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }, "writer", 64L << 20);
        writer.start();
        writer.join();
        assertNotNull(refused[0]);
    }

    @Test
    void eachLimitCounts() {
        assertNull(LegacyDeserialization.overLimit(info(null, -1, 500, 10_000_000, 256L << 20)));
        assertNotNull(LegacyDeserialization.overLimit(info(null, -1, 501, 1, 1)));
        assertNotNull(LegacyDeserialization.overLimit(info(null, -1, 1, 10_000_001, 1)));
        assertNotNull(LegacyDeserialization.overLimit(info(null, -1, 1, 1, (256L << 20) + 1)));
        assertNull(LegacyDeserialization.overLimit(info(byte[].class, 64L << 20, 1, 1, 1)));
        assertNotNull(LegacyDeserialization.overLimit(info(int[].class, 64L << 20, 1, 1, 1)));
    }

    private static ObjectInputFilter.FilterInfo info(Class<?> type, long length, long depth, long references, long bytes) {
        return new ObjectInputFilter.FilterInfo() {
            @Override
            public Class<?> serialClass() {
                return type;
            }

            @Override
            public long arrayLength() {
                return length;
            }

            @Override
            public long depth() {
                return depth;
            }

            @Override
            public long references() {
                return references;
            }

            @Override
            public long streamBytes() {
                return bytes;
            }
        };
    }
}
