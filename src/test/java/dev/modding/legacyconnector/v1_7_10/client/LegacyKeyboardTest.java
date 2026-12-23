package dev.modding.legacyconnector.v1_7_10.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import legacyconnector.v1_7_10.org.lwjgl.input.Keyboard;
import org.junit.jupiter.api.Test;

class LegacyKeyboardTest {
    @Test void configNamesDoNotRequireAWindowOrKeyboardLayout() {
        assertEquals(0, Keyboard.getKeyIndex("NONE"));
        assertEquals(16, Keyboard.getKeyIndex("q"));
        assertEquals(41, Keyboard.getKeyIndex("GRAVE"));
        assertEquals(55, Keyboard.getKeyIndex("MULTIPLY"));
        assertEquals(0, Keyboard.getKeyIndex("unknown"));
        assertEquals("LBRACKET", Keyboard.getKeyName(26));
    }
}
