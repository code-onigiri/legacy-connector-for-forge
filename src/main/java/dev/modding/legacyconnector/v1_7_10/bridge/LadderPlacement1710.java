package dev.modding.legacyconnector.v1_7_10.bridge;

/**
 * 1.7.10's {@code BlockLadder.onBlockPlaced}: the wall a ladder hangs on. The clicked side wins when the block behind it is solid there;
 * while the metadata is still 0 (a mod that places a ladder from code passes side 0), the first solid wall in the order south wall
 * (meta 2), north wall (3), east wall (4), west wall (5) is taken, a later one replacing an earlier one.
 */
public final class LadderPlacement1710 {
    private LadderPlacement1710() {}

    /**
     * @param southSolid the block at z+1 holds a ladder on its north face (ladder meta 2, faces north)
     * @param northSolid the block at z-1 holds one on its south face (meta 3)
     * @param eastSolid the block at x+1 holds one on its west face (meta 4)
     * @param westSolid the block at x-1 holds one on its east face (meta 5)
     */
    public static int meta(int side, int meta, boolean southSolid, boolean northSolid, boolean eastSolid, boolean westSolid) {
        int result = meta;
        if ((result == 0 || side == 2) && southSolid) result = 2;
        if ((result == 0 || side == 3) && northSolid) result = 3;
        if ((result == 0 || side == 4) && eastSolid) result = 4;
        if ((result == 0 || side == 5) && westSolid) result = 5;
        return result;
    }
}
