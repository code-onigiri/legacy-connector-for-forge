package legacyconnector.v1_7_10.net.minecraft.client.renderer.tileentity;

import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.block.BlockPistonBase;
import legacyconnector.v1_7_10.net.minecraft.block.material.Material;
import legacyconnector.v1_7_10.net.minecraft.client.Minecraft;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.RenderBlocks;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.RenderHelper;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.Tessellator;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap;
import legacyconnector.v1_7_10.net.minecraft.init.Blocks;
import legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity;
import legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityPiston;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import legacyconnector.v1_7_10.org.lwjgl.opengl.GL11;

/**
 * 1.7.10's renderer of a block a piston moves. The game's own moving pistons are drawn by the modern renderer; this one serves legacy code that
 * draws a tile entity itself through the dispatcher (a ship or a schematic that carries a piston caught halfway) and that points
 * {@link #field_147516_b}, its only instance field, at another block view first.
 */
public class TileEntityRendererPiston extends TileEntitySpecialRenderer {
    /** The block renderer; a new one per world, as in 1.7.10, and one without a view until the first world is known. */
    private RenderBlocks field_147516_b = new RenderBlocks();

    public void renderTileEntityAt(TileEntityPiston piston, double x, double y, double z, float partialTicks) {
        Block block = piston.getStoredBlockID();
        float progress = piston.func_145860_a(partialTicks);
        if (block == null || block.getMaterial() == Material.air || progress >= 1.0F) return;
        if (field_147516_b.blockAccess == null) field_147516_b.blockAccess = piston.getWorldObj();
        int bx = piston.xCoord, by = piston.yCoord, bz = piston.zCoord;
        Tessellator tessellator = Tessellator.mcc$get$instance();
        bindTexture(TextureMap.locationBlocksTexture);
        RenderHelper.disableStandardItemLighting();
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glShadeModel(Minecraft.isAmbientOcclusionEnabled() ? GL11.GL_SMOOTH : GL11.GL_FLAT);
        tessellator.startDrawingQuads();
        tessellator.setTranslation((float) x - bx + piston.func_145865_b(partialTicks), (float) y - by + piston.func_145862_c(partialTicks),
                (float) z - bz + piston.func_145859_d(partialTicks));
        tessellator.setColorOpaque_F(1.0F, 1.0F, 1.0F);
        if (block == Blocks.piston_head && progress < 0.5F) {
            field_147516_b.renderPistonExtensionAllFaces(block, bx, by, bz, false);
        } else if (piston.shouldPistonHeadBeRendered() && !piston.isExtending() && block instanceof BlockPistonBase base) {
            // a piston that pulls its head in: the head moves, the base stays
            Blocks.piston_head.func_150086_a(base.getPistonExtensionTexture());
            field_147516_b.renderPistonExtensionAllFaces(Blocks.piston_head, bx, by, bz, progress < 0.5F);
            Blocks.piston_head.clearHeadTexture();
            tessellator.setTranslation((float) x - bx, (float) y - by, (float) z - bz);
            field_147516_b.renderPistonBaseAllFaces(block, bx, by, bz);
        } else {
            field_147516_b.renderBlockAllFaces(block, bx, by, bz);
        }
        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        tessellator.draw();
        RenderHelper.enableStandardItemLighting();
    }

    @Override
    public void renderTileEntityAt(TileEntity te, double x, double y, double z, float partialTicks) {
        if (te instanceof TileEntityPiston piston) renderTileEntityAt(piston, x, y, z, partialTicks);
    }

    @Override
    public void onWorldChange(World world) {
        field_147516_b = new RenderBlocks(world);
    }
}
