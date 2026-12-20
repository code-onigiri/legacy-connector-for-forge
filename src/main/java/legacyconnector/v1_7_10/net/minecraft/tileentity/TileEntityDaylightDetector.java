package legacyconnector.v1_7_10.net.minecraft.tileentity;

/**
 * The daylight sensor's tile entity: in 1.7.10 it only asked its block to update its power every 20 ticks; the modern block entity does that
 * itself, so a view has nothing to do (mods test {@code instanceof TileEntityDaylightDetector}).
 */
public class TileEntityDaylightDetector extends TileEntity {
}
