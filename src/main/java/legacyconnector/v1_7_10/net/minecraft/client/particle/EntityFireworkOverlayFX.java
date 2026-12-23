package legacyconnector.v1_7_10.net.minecraft.client.particle;

import legacyconnector.v1_7_10.net.minecraft.client.renderer.Tessellator;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/** The flash in the middle of a firework explosion: four ticks, growing and fading. */
public class EntityFireworkOverlayFX extends EntityFX {
    protected EntityFireworkOverlayFX(World world, double x, double y, double z) {
        super(world, x, y, z);
        this.particleMaxAge = 4;
    }

    @Override
    public void renderParticle(Tessellator t, float partialTicks, float rx, float rxz, float rz, float ryz, float rxy) {
        float age = particleAge + partialTicks - 1.0F;
        float size = 7.1F * (float) Math.sin(age * 0.25F * (float) Math.PI);
        particleAlpha = Math.max(0, 0.6F - age * 0.25F * 0.5F);
        float x = (float) (mcc$get$prevPosX(this) + (mcc$x() - mcc$get$prevPosX(this)) * partialTicks - interpPosX);
        float y = (float) (mcc$get$prevPosY(this) + (mcc$y() - mcc$get$prevPosY(this)) * partialTicks - interpPosY);
        float z = (float) (mcc$get$prevPosZ(this) + (mcc$z() - mcc$get$prevPosZ(this)) * partialTicks - interpPosZ);
        t.setColorRGBA_F(particleRed, particleGreen, particleBlue, particleAlpha);
        t.addVertexWithUV(x - rx * size - ryz * size, y - rxz * size, z - rz * size - rxy * size, 0.5D, 0.375D);
        t.addVertexWithUV(x - rx * size + ryz * size, y + rxz * size, z - rz * size + rxy * size, 0.5D, 0.125D);
        t.addVertexWithUV(x + rx * size + ryz * size, y + rxz * size, z + rz * size + rxy * size, 0.25D, 0.125D);
        t.addVertexWithUV(x + rx * size - ryz * size, y - rxz * size, z + rz * size - rxy * size, 0.25D, 0.375D);
    }
}
