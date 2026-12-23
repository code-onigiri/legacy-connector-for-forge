package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class TypedChatTest {
    @Test
    void blanksAreNormalizedAndFormattingIsRefused() {
        assertEquals("/give me", TypedChat.clean("  /give   me "));
        assertNull(TypedChat.clean("   "));
        assertNull(TypedChat.clean(null));
        assertNull(TypedChat.clean("a\u00a7cb"));
    }
}
