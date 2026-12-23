package dev.modding.legacyconnector.compat.jdk;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Shim classes list their fields in the order Forge's patched 1.12.2 and 1.7.10 classes declared them (mods take fields by position). */
class LegacyFieldOrderTest {
    private static final String P = "legacyconnector.v1_12_2.net.minecraft.";


    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(P + name, false, LegacyFieldOrderTest.class.getClassLoader());
    }

    @Test
    void the1122TableIsForgesOrder() {
        assertTrue(LegacyFieldOrder.isForgeOrder("1.12.2"));
        // Forge replaced BlockColors' map with its own at index 0 (Mystcraft reads it by index)
        assertEquals("blockColorMap", LegacyFieldOrder.table("1.12.2").get("net/minecraft/client/renderer/color/BlockColors")[0]);
    }

    /** SpeedsterHeroes: {@code EntityLivingBase.class.getDeclaredFields()[49]} is {@code isJumping} on Forge 1.12.2. */
    @Test
    void entityLivingBaseField49IsIsJumping() throws Exception {
        Class<?> elb = type("entity.EntityLivingBase");
        Field[] fields = ReflectionCompat.getDeclaredFields(elb);
        assertEquals("isJumping", fields[49].getName());
        assertEquals(boolean.class, fields[49].getType());
        String[] order = LegacyFieldOrder.table("1.12.2").get("net/minecraft/entity/EntityLivingBase");
        // every table slot is filled (by the shim's field or a stand-in of the field's kind), then every field of the shim not in the table
        for (int i = 0; i < order.length; i++) {
            assertTrue(fields[i].getName().equals(order[i]) || dev.modding.legacyconnector.v1_7_10.bridge.CoremodFields.isSlot(fields[i]),
                    "slot " + i + " " + order[i] + " is " + fields[i]);
        }
        for (Field f : elb.getDeclaredFields()) assertTrue(Arrays.asList(fields).contains(f), f.getName());
    }

    /** A field the shim lacks keeps its slot: a stand-in that holds its value per object, and on its class when static. */
    @Test
    void standInsHoldTheirValue() throws Exception {
        class Holder {
            int present;
        }
        var entry = LegacyFieldOrder.parse(new String[] {"absentInt:I", "present:I", "absentStatic:Ls"}, 0);
        Field[] out = LegacyFieldOrder.reorder(Holder.class, Holder.class.getDeclaredFields(), entry);
        assertTrue(dev.modding.legacyconnector.v1_7_10.bridge.CoremodFields.isSlot(out[0]));
        assertEquals("present", out[1].getName());
        assertTrue(dev.modding.legacyconnector.v1_7_10.bridge.CoremodFields.isSlot(out[2]));
        Holder a = new Holder();
        Holder b = new Holder();
        assertEquals(0, ReflectionCompat.getInt(out[0], a));
        ReflectionCompat.setInt(out[0], a, 7);
        assertEquals(7, ReflectionCompat.getInt(out[0], a));
        assertEquals(0, ReflectionCompat.getInt(out[0], b));
        ReflectionCompat.set(out[2], null, "kept");
        assertEquals("kept", ReflectionCompat.get(out[2], null));
    }

    /** 1.7.10's table is Forge's order too: Aether 1.7.10 sets EntityRenderer field 7, the item renderer, by index. */
    @Test
    void the1710TableIsForgesOrder() throws Exception {
        assertTrue(LegacyFieldOrder.isForgeOrder("1.7.10"));
        assertEquals("itemRenderer", LegacyFieldOrder.table("1.7.10").get("net/minecraft/client/renderer/EntityRenderer")[7]);
        // Forge put its NBT tag name first in EntityPlayer; the inventory follows the two spawn maps
        Class<?> player = Class.forName("legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer", false, LegacyFieldOrderTest.class.getClassLoader());
        Field[] fields = ReflectionCompat.getDeclaredFields(player);
        assertEquals("inventory", fields[3].getName());
        String[] order = LegacyFieldOrder.table("1.7.10").get("net/minecraft/entity/player/EntityPlayer");
        for (int i = 0; i < order.length; i++) {
            assertTrue(fields[i].getName().equals(order[i]) || dev.modding.legacyconnector.v1_7_10.bridge.CoremodFields.isSlot(fields[i]),
                    "slot " + i + " " + order[i] + " is " + fields[i]);
        }
    }

    @Test
    void otherClassesKeepTheJvmOrder() {
        assertArrayEquals(String.class.getDeclaredFields(), ReflectionCompat.getDeclaredFields(String.class));
    }

    @Test
    void reorderPutsExtrasLast() {
        class Sample {
            int extra;
            int b;
            int a;
        }
        Field[] out = LegacyFieldOrder.reorder(Sample.class, Sample.class.getDeclaredFields(), LegacyFieldOrder.parse(new String[] {"a:I", "b:I"}, 0));
        assertEquals("a", out[0].getName());
        assertEquals("b", out[1].getName());
        assertTrue(Arrays.stream(out).skip(2).anyMatch(f -> f.getName().equals("extra")));
    }
}
