package dev.modding.legacyconnector.compat.jdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InvalidClassException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The deny-by-default filter of hosted code's Java deserialization ({@link LegacyDeserialization}). */
class LegacyDeserializationTest {
    /** A class of the calling mod (same code source as this test). */
    record OwnData(String name, int count) implements Serializable {}

    @BeforeEach
    void enforce() {
        LegacyDeserialization.forcedMode = LegacyDeserialization.Mode.ENFORCE;
        LegacyDeserialization.dependencySources = c -> Set.of();
    }

    @AfterEach
    void reset() {
        LegacyDeserialization.forcedMode = null;
    }

    private static byte[] write(Object o) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ObjectOutputStream s = new ObjectOutputStream(out)) {
            s.writeObject(o);
        }
        return out.toByteArray();
    }

    private static Object read(byte[] data) throws IOException, ClassNotFoundException {
        try (ObjectInputStream s = LegacyDeserialization.objectInputStream(new ByteArrayInputStream(data))) {
            return s.readObject();
        }
    }

    @Test
    void jdkValuesAndOwnClassesPass() throws Exception {
        List<String> list = new ArrayList<>(List.of("a", "b"));
        Map<String, int[]> map = new HashMap<>(Map.of("k", new int[] {1, 2}));
        assertEquals(list, read(write(list)));
        assertEquals(1, ((int[]) ((Map<?, ?>) read(write(map))).get("k"))[0]);
        assertEquals(new OwnData("x", 3), read(write(new OwnData("x", 3))));
        assertEquals(new java.math.BigDecimal("1.5"), read(write(new java.math.BigDecimal("1.5"))));
        assertEquals(com.google.common.collect.ImmutableList.of(1, 2), read(write(com.google.common.collect.ImmutableList.of(1, 2))));
    }

    @Test
    void aGadgetClassIsRefused() throws Exception {
        // a JDK class outside the value types (JMX: the trigger of several known chains)
        byte[] jmx = write(new javax.management.BadAttributeValueExpException("x"));
        assertThrows(InvalidClassException.class, () -> read(jmx));
        // a gadget package shaded into the mod itself (same code source as the caller) is still refused
        byte[] shaded = write(new dev.modding.legacyconnector.compat.jdk.shadow.org.apache.commons.collections.functors.FakeTransformer());
        assertThrows(InvalidClassException.class, () -> read(shaded));
        // nested inside an allowed collection
        byte[] nested = write(new ArrayList<>(List.of(new javax.management.BadAttributeValueExpException("y"))));
        assertThrows(InvalidClassException.class, () -> read(nested));
    }

    @Test
    void aDependencysClassPassesOnlyAsADependency() throws Exception {
        byte[] vector = write(new org.joml.Vector3f(1, 2, 3));
        assertThrows(InvalidClassException.class, () -> read(vector));
        String jomlSource = LegacyDeserialization.sourceKey(org.joml.Vector3f.class);
        LegacyDeserialization.dependencySources = c -> c == LegacyDeserializationTest.class ? Set.of(jomlSource) : Set.of();
        assertEquals(new org.joml.Vector3f(1, 2, 3), read(vector));
    }

    @Test
    void platformExceptionsPassWithTheirCauses() throws Exception {
        Exception e = new java.nio.file.NoSuchFileException("skin.armour");
        e.initCause(new com.google.gson.JsonSyntaxException("bad"));
        Exception read = (Exception) read(write(e));
        assertEquals("skin.armour", read.getMessage());
        assertEquals(com.google.gson.JsonSyntaxException.class, read.getCause().getClass());
    }

    @Test
    void logModeReportsButAllows() throws Exception {
        LegacyDeserialization.forcedMode = LegacyDeserialization.Mode.LOG;
        Object o = read(write(new javax.management.BadAttributeValueExpException("x")));
        assertEquals(javax.management.BadAttributeValueExpException.class, o.getClass());
    }

    @Test
    void offModeInstallsNoFilter() throws Exception {
        LegacyDeserialization.forcedMode = LegacyDeserialization.Mode.OFF;
        try (ObjectInputStream s = LegacyDeserialization.objectInputStream(new ByteArrayInputStream(write("x")))) {
            assertFalse(s.getObjectInputFilter() instanceof LegacyDeserialization.Guard);
        }
    }

    @Test
    void aModsOwnFilterRunsWithTheGuardAndCanBeSetOnce() throws Exception {
        try (ObjectInputStream s = LegacyDeserialization.objectInputStream(new ByteArrayInputStream(write(new ArrayList<>(List.of(1)))))) {
            // (strings are written natively and never reach a filter)
            ObjectInputFilter noIntegers = info -> info.serialClass() == Integer.class ? ObjectInputFilter.Status.REJECTED : ObjectInputFilter.Status.UNDECIDED;
            LegacyDeserialization.setObjectInputFilter(s, noIntegers);
            assertThrows(IllegalStateException.class, () -> LegacyDeserialization.setObjectInputFilter(s, noIntegers));
            assertThrows(InvalidClassException.class, s::readObject);
        }
    }

    @Test
    void commonsLangDeserializeIsGuarded() throws Exception {
        assertEquals("x", LegacyDeserialization.deserialize(write("x")));
        byte[] jmx = write(new javax.management.BadAttributeValueExpException("x"));
        assertThrows(org.apache.commons.lang3.SerializationException.class, () -> LegacyDeserialization.deserialize(jmx));
    }
}
