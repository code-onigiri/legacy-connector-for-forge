package legacyconnector.v1_12_2.net.minecraft.client.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import legacyconnector.v1_12_2.net.minecraft.client.Minecraft;
import legacyconnector.v1_12_2.net.minecraft.client.gui.inventory.GuiContainer;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.GlStateManager;
import legacyconnector.v1_12_2.net.minecraft.client.resources.I18n;
import legacyconnector.v1_12_2.net.minecraft.enchantment.Enchantment;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.entity.player.InventoryPlayer;
import legacyconnector.v1_12_2.net.minecraft.entity.player.PlayerCapabilities;
import legacyconnector.v1_12_2.net.minecraft.inventory.ContainerEnchantment;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.EnchantmentNameParts;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraft.util.math.MathHelper;
import legacyconnector.v1_12_2.net.minecraft.util.text.TextFormatting;
import legacyconnector.v1_12_2.net.minecraft.world.IWorldNameable;
import legacyconnector.v1_12_2.net.minecraft.world.World;

/**
 * 1.12.2's enchanting table screen over a {@link ContainerEnchantment}. The game's own table opens it when a mod's mixin gives the container
 * slots or values of its own ({@code EnchantingTable1122}). Methods, locals and the order of the calls are vanilla's: mixins select them by
 * name and ordinal.
 */
public class GuiEnchantment extends GuiContainer {
    private static final ResourceLocation ENCHANTMENT_TABLE_GUI_TEXTURE = new ResourceLocation("textures/gui/container/enchanting_table.png");
    private static final ResourceLocation ENCHANTMENT_TABLE_BOOK_TEXTURE = new ResourceLocation("textures/entity/enchanting_table_book.png");
    private static final legacyconnector.v1_12_2.net.minecraft.client.model.ModelBook MODEL_BOOK = new legacyconnector.v1_12_2.net.minecraft.client.model.ModelBook();
    private final InventoryPlayer playerInventory;
    private final Random random = new Random();
    private final ContainerEnchantment container;
    public int ticks;
    public float flip;
    public float oFlip;
    public float flipT;
    public float flipA;
    public float open;
    public float oOpen;
    private ItemStack last = ItemStack.EMPTY;
    private final IWorldNameable nameable;
    /** The title the server sent (the table's name), used when there is no {@link #nameable}. */
    private String mcc$title;

    public GuiEnchantment(InventoryPlayer inventory, World worldIn, IWorldNameable nameable) {
        super(new ContainerEnchantment(inventory, worldIn));
        this.playerInventory = inventory;
        this.container = (ContainerEnchantment) this.inventorySlots;
        this.nameable = nameable;
    }

    public void mcc$title(String title) {
        this.mcc$title = title;
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        String title = nameable != null ? nameable.getDisplayName().getUnformattedText() : mcc$title != null ? mcc$title : I18n.format("container.enchant");
        this.fontRenderer.drawString(title, 12, 5, 4210752);
        this.fontRenderer.drawString(this.playerInventory.getDisplayName().getUnformattedText(), 8, this.ySize - 96 + 2, 4210752);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        this.tickBook();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        int i = (this.width - this.xSize) / 2;
        int j = (this.height - this.ySize) / 2;
        for (int k = 0; k < 3; ++k) {
            int l = mouseX - (i + 60);
            int i1 = mouseY - (j + 14 + 19 * k);
            if (l >= 0 && i1 >= 0 && l < 108 && i1 < 19 && this.container.enchantItem(Minecraft.mcc$get$player(this.mc), k)) {
                this.mc.playerController.sendEnchantPacket(this.container.windowId, k);
            }
        }
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        this.mc.getTextureManager().bindTexture(ENCHANTMENT_TABLE_GUI_TEXTURE);
        int i = (this.width - this.xSize) / 2;
        int j = (this.height - this.ySize) / 2;
        this.drawTexturedModalRect(i, j, 0, 0, this.xSize, this.ySize);
        dev.modding.legacyconnector.v1_12_2.client.EnchantingBook1122.draw(i, j, this.oOpen + (this.open - this.oOpen) * partialTicks,
                this.oFlip + (this.flip - this.oFlip) * partialTicks);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        EnchantmentNameParts.getInstance().reseedRandomGenerator((long) this.container.xpSeed);
        int k = this.container.getLapisAmount();
        for (int l = 0; l < 3; ++l) {
            int i1 = i + 60;
            int j1 = i1 + 20;
            this.zLevel = 0.0F;
            this.mc.getTextureManager().bindTexture(ENCHANTMENT_TABLE_GUI_TEXTURE);
            int k1 = this.container.enchantLevels[l];
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            if (k1 == 0) {
                this.drawTexturedModalRect(i1, j + 14 + 19 * l, 0, 185, 108, 19);
            } else {
                String s = "" + k1;
                int l1 = 86 - this.fontRenderer.getStringWidth(s);
                String s1 = EnchantmentNameParts.getInstance().generateNewRandomName(this.fontRenderer, l1);
                FontRenderer fontrenderer = this.mc.standardGalacticFontRenderer;
                int i2 = 6839882;
                if ((k < l + 1 || EntityPlayer.mcc$get$experienceLevel(Minecraft.mcc$get$player(this.mc)) < k1) && !mcc$creative()
                        || this.container.enchantClue[l] == -1) {
                    this.drawTexturedModalRect(i1, j + 14 + 19 * l, 0, 185, 108, 19);
                    this.drawTexturedModalRect(i1 + 1, j + 15 + 19 * l, 16 * l, 239, 16, 16);
                    fontrenderer.drawSplitString(s1, j1, j + 16 + 19 * l, l1, (i2 & 16711422) >> 1);
                    i2 = 4226832;
                } else {
                    int j2 = mouseX - (i + 60);
                    int k2 = mouseY - (j + 14 + 19 * l);
                    if (j2 >= 0 && k2 >= 0 && j2 < 108 && k2 < 19) {
                        this.drawTexturedModalRect(i1, j + 14 + 19 * l, 0, 204, 108, 19);
                        i2 = 16777088;
                    } else {
                        this.drawTexturedModalRect(i1, j + 14 + 19 * l, 0, 166, 108, 19);
                    }
                    this.drawTexturedModalRect(i1 + 1, j + 15 + 19 * l, 16 * l, 223, 16, 16);
                    fontrenderer.drawSplitString(s1, j1, j + 16 + 19 * l, l1, i2);
                    i2 = 8453920;
                }
                fontrenderer = this.fontRenderer;
                fontrenderer.drawStringWithShadow(s, (float) (j1 + 86 - fontrenderer.getStringWidth(s)), (float) (j + 16 + 19 * l + 7), i2);
            }
        }
    }

    private boolean mcc$creative() {
        return PlayerCapabilities.mcc$get$isCreativeMode(EntityPlayer.mcc$get$capabilities(Minecraft.mcc$get$player(this.mc)));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        this.renderHoveredToolTip(mouseX, mouseY);
        boolean flag = mcc$creative();
        int i = this.container.getLapisAmount();
        for (int j = 0; j < 3; ++j) {
            int k = this.container.enchantLevels[j];
            Enchantment enchantment = Enchantment.getEnchantmentByID(this.container.enchantClue[j]);
            int l = this.container.worldClue[j];
            int i1 = j + 1;
            if (this.isPointInRegion(60, 14 + 19 * j, 108, 17, mouseX, mouseY) && k > 0) {
                List<String> list = new ArrayList<>();
                list.add("" + TextFormatting.WHITE + TextFormatting.ITALIC
                        + I18n.format("container.enchant.clue", enchantment == null ? "" : enchantment.getTranslatedName(l)));
                if (enchantment == null) {
                    list.add("");
                    list.add(TextFormatting.RED + I18n.format("neoforge.container.enchant.limitedEnchantability"));
                } else if (!flag) {
                    list.add("");
                    if (EntityPlayer.mcc$get$experienceLevel(Minecraft.mcc$get$player(this.mc)) < k) {
                        list.add(TextFormatting.RED + I18n.format("container.enchant.level.requirement", k));
                    } else {
                        String s = i1 == 1 ? I18n.format("container.enchant.lapis.one") : I18n.format("container.enchant.lapis.many", i1);
                        TextFormatting textformatting = i >= i1 ? TextFormatting.GRAY : TextFormatting.RED;
                        list.add(textformatting + "" + s);
                        s = i1 == 1 ? I18n.format("container.enchant.level.one") : I18n.format("container.enchant.level.many", i1);
                        list.add(TextFormatting.GRAY + "" + s);
                    }
                }
                this.drawHoveringText(list, mouseX, mouseY);
                break;
            }
        }
    }

    public void tickBook() {
        ItemStack itemstack = this.inventorySlots.getSlot(0).getStack();
        if (!ItemStack.areItemStacksEqual(itemstack, this.last)) {
            this.last = itemstack.copy();
            do {
                this.flipT += (float) (this.random.nextInt(4) - this.random.nextInt(4));
            } while (this.flip <= this.flipT + 1.0F && this.flip >= this.flipT - 1.0F);
        }
        ++this.ticks;
        this.oFlip = this.flip;
        this.oOpen = this.open;
        boolean flag = false;
        for (int i = 0; i < 3; ++i) if (this.container.enchantLevels[i] != 0) flag = true;
        this.open = MathHelper.clamp(this.open + (flag ? 0.2F : -0.2F), 0.0F, 1.0F);
        float f1 = MathHelper.clamp((this.flipT - this.flip) * 0.4F, -0.2F, 0.2F);
        this.flipA += (f1 - this.flipA) * 0.9F;
        this.flip += this.flipA;
    }
}
