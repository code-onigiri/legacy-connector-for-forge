package dev.modding.legacyconnector.v1_7_10;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.util.function.Consumer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Forge 1.20.1 has no event for client extensions: a host without initializeClient draws nothing (every IItemRenderer item was invisible). */
class ClientExtensionsTest {
    @ParameterizedTest
    @ValueSource(strings = {"v1_7_10.adapter.LegacyItemAdapter", "v1_7_10.adapter.LegacyBlockItemAdapter", "v1_7_10.adapter.LegacyPlainBlockAdapter",
            "v1_7_10.adapter.LegacyRailBlockAdapter", "v1_7_10.bridge.PotionBridge$LegacyMobEffect", "v1_12_2.adapter.Legacy1122Item",
            "v1_12_2.adapter.Legacy1122BlockItem", "v1_12_2.adapter.Legacy1122PlainBlock", "v1_12_2.adapter.Legacy1122RailBlock",
            "v1_12_2.entity.Effects1122$LegacyEffect"})
    void hostsRegisterTheirClientExtensions(String name) throws ClassNotFoundException {
        Class<?> host = Class.forName("dev.modding.legacyconnector." + name, false, getClass().getClassLoader());
        assertDoesNotThrow(() -> host.getDeclaredMethod("initializeClient", Consumer.class));
    }
}
