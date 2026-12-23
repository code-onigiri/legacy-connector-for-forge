package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** The panel image a legacy creative tab names (#705's tan tab). */
class CreativeTabLookTest {
    @Test void aNamedPanelIsUsed() {
        assertEquals("minecraft:textures/gui/container/creative_inventory/tab_furniture.png", CreativeTabLook.background(CreativeTabLook.image("furniture.png")).toString());
        assertEquals("mymod:textures/gui/tab.png", CreativeTabLook.background("mymod:textures/gui/Tab.png").toString());
    }

    @Test void anImageNobodyShipsLeavesTheUsualPanel() {
        assertNull(CreativeTabLook.background(CreativeTabLook.image("furniture.png"), id -> false));
        assertEquals("minecraft:" + CreativeTabLook.image("item_search.png"), CreativeTabLook.background(CreativeTabLook.image("item_search.png"), id -> false).toString());
    }

    @Test void theUsualPanelIsLeftAlone() {
        assertNull(CreativeTabLook.background(CreativeTabLook.image("items.png")));
        assertNull(CreativeTabLook.background("minecraft:" + CreativeTabLook.image(null)));
        assertNull(CreativeTabLook.background(null));
    }
}
