package dev.modding.legacyconnector.v1_7_10.client;

import legacyconnector.v1_7_10.net.minecraft.potion.Potion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.client.extensions.common.IClientMobEffectExtensions;
import dev.modding.legacyconnector.v1_7_10.bridge.PotionBridge;

/**
 * Status icons of mod potions. A modern effect's icon is the sprite {@code mob_effect/<name>}, which mod potions do not have
 * (the HUD and the inventory showed the missing texture). 1.7.10 drew {@code getStatusIconIndex()} as an 18x18 cell of the
 * texture bound at that moment: vanilla's inventory.png, or the mod's own sheet when the potion binds one inside that method
 * (the usual way). Cells of vanilla's sheet are drawn as the vanilla effect with that icon; a potion without an icon draws none.
 */
public final class LegacyEffectIcons {
    /** Stands for 1.7.10's inventory.png while the potion picks its icon. */
    private static final ResourceLocation VANILLA_SHEET = new ResourceLocation("minecraft", "textures/gui/container/inventory.png");

    private LegacyEffectIcons() {}

    public static IClientMobEffectExtensions extension() {
        return new IClientMobEffectExtensions() {
            @Override
            public boolean renderInventoryIcon(MobEffectInstance instance, EffectRenderingInventoryScreen<?> screen, GuiGraphics graphics, int x, int y,
                    int blitOffset) {
                draw(instance, graphics, x, y + 7, 1.0F);
                renderInventoryEffect(instance, graphics, x, y);
                return true;
            }

            /** Forge's shouldRenderInvText: false leaves the name and time out of the inventory's effect panel (true here = drawn, nothing more). */
            @Override
            public boolean renderInventoryText(MobEffectInstance instance, EffectRenderingInventoryScreen<?> screen, GuiGraphics graphics, int x, int y,
                    int blitOffset) {
                Potion potion = PotionBridge.legacyOf(instance.getEffect());
                if (potion == null) return false;
                try {
                    return !potion.shouldRenderInvText(legacyconnector.v1_7_10.net.minecraft.potion.PotionEffect.mcc$wrap(instance));
                } catch (RuntimeException | LinkageError e) {
                    return false;
                }
            }

            @Override
            public boolean renderGuiIcon(MobEffectInstance instance, net.minecraft.client.gui.Gui gui, GuiGraphics graphics, int x, int y, float z,
                    float alpha) {
                draw(instance, graphics, x + 3, y + 3, alpha);
                return true;
            }
        };
    }

    /** Forge 1.7.10's InventoryEffectRenderer called the potion's {@code renderInventoryEffect} for each row, at the row's corner (mods draw their icon there). */
    private static void renderInventoryEffect(MobEffectInstance instance, GuiGraphics graphics, int x, int y) {
        Potion potion = PotionBridge.legacyOf(instance.getEffect());
        if (potion == null || !OWN_ROW.get(potion.getClass())) return;
        ResourceLocation previous = RenderContext.texture();
        RenderContext.beginGui(graphics);
        try {
            potion.renderInventoryEffect(x, y, legacyconnector.v1_7_10.net.minecraft.potion.PotionEffect.mcc$wrap(instance),
                    legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft());
        } catch (RuntimeException | LinkageError e) {
            // the row keeps the icon drawn above
        } finally {
            RenderContext.end();
            if (previous != null) RenderContext.bindTexture(previous);
        }
    }

    /** Whether the potion's class draws something of its own in the inventory. */
    private static final ClassValue<Boolean> OWN_ROW = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> k = type; k != null && k != Potion.class; k = k.getSuperclass()) {
                try {
                    k.getDeclaredMethod("renderInventoryEffect", int.class, int.class, legacyconnector.v1_7_10.net.minecraft.potion.PotionEffect.class,
                            legacyconnector.v1_7_10.net.minecraft.client.Minecraft.class);
                    return true;
                } catch (NoSuchMethodException ignored) {
                    // keep looking up
                } catch (LinkageError e) {
                    return false;
                }
            }
            return false;
        }
    };

    private static void draw(MobEffectInstance instance, GuiGraphics graphics, int x, int y, float alpha) {
        Potion potion = PotionBridge.legacyOf(instance.getEffect());
        if (potion == null) return;
        ResourceLocation previous = RenderContext.texture();
        try {
            if (!potion.hasStatusIcon()) return;
            RenderContext.bindTexture(VANILLA_SHEET);
            int index = potion.getStatusIconIndex();
            ResourceLocation sheet = RenderContext.texture();
            graphics.setColor(1.0F, 1.0F, 1.0F, alpha);
            try {
                if (sheet == null || sheet.equals(VANILLA_SHEET)) {
                    var vanilla = PotionBridge.vanillaWithIcon(index);
                    if (vanilla != null) graphics.blit(x, y, 0, 18, 18, Minecraft.getInstance().getMobEffectTextures().get(vanilla));
                } else {
                    graphics.blit(sheet, x, y, index % 8 * 18, 198 + index / 8 * 18, 18, 18, 256, 256);
                }
            } finally {
                graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
        } catch (RuntimeException | LinkageError e) {
            // no icon rather than a broken HUD
        } finally {
            if (previous != null) RenderContext.bindTexture(previous);
        }
    }
}
