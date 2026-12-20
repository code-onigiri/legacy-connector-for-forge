package legacyconnector.v1_12_2.compat.botania;

import legacyconnector.v1_12_2.net.minecraft.client.Minecraft;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** 1.12.2's holder of loose icons: the sprites of the same textures the hosted version's blocks registered. */
public final class MiscellaneousIcons {
    public static final MiscellaneousIcons INSTANCE = new MiscellaneousIcons();

    public final TextureAtlasSprite manaWater = sprite("blocks/manaWater"), corporeaIconStar = sprite("items/corporeaSparkStar"), phiFlowerIcon = sprite("items/phiFlower"),
            goldfishIcon = sprite("items/goldfish"), nerfBatIcon = sprite("items/nerfBat");

    private static TextureAtlasSprite sprite(String path) {
        return Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite("botania:" + path);
    }
}
