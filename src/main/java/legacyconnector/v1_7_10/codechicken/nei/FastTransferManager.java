package legacyconnector.v1_7_10.codechicken.nei;

import legacyconnector.v1_7_10.net.minecraft.client.Minecraft;
import legacyconnector.v1_7_10.net.minecraft.client.gui.inventory.GuiContainer;

/** NEI's slot clicks: what overlay handlers move a recipe's ingredients with. Each click is the player's own, done here and sent to the server. */
public class FastTransferManager {
    public static void clickSlot(GuiContainer window, int slotIndex) {
        clickSlot(window, slotIndex, 0);
    }

    public static void clickSlot(GuiContainer window, int slotIndex, int button) {
        clickSlot(window, slotIndex, button, 0);
    }

    public static void clickSlot(GuiContainer window, int slotIndex, int button, int modifier) {
        if (window == null || window.inventorySlots == null || slotIndex < 0 || slotIndex >= window.inventorySlots.inventorySlots.size()) return;
        Minecraft mc = Minecraft.getMinecraft();
        mc.playerController.windowClick(window.inventorySlots.windowId, slotIndex, button, modifier, Minecraft.mcc$get$thePlayer(mc));
    }
}
