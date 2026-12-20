package legacyconnector.v1_7_10.net.minecraft.world.gen.structure;

/** The stronghold generator. The modern overworld has strongholds already; for dimensions that create one this places none. */
public class MapGenStronghold extends MapGenStructure {
    public MapGenStronghold() {
    }

    @Override
    public String getStructureName() {
        return "Stronghold";
    }

    @Override
    protected boolean canSpawnStructureAtCoords(int x, int z) {
        return false;
    }

    @Override
    protected StructureStart getStructureStart(int x, int z) {
        return null;
    }

    /** The strongholds of the modern world this generator was given (1.7.10 listed each ring position's chunk centre at y 64). */
    @Override
    protected java.util.List getCoordList() {
        if (!(worldObj != null && worldObj.mcc$levelObject() instanceof net.minecraft.server.level.ServerLevel level)) return null;
        try {
            var sets = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
            var set = sets.get(net.minecraft.world.level.levelgen.structure.BuiltinStructureSets.STRONGHOLDS);
            if (set == null || !(set.placement() instanceof net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement rings)) return null;
            var positions = level.getChunkSource().getGeneratorState().getRingPositionsFor(rings);
            if (positions == null) return null;
            java.util.List<legacyconnector.v1_7_10.net.minecraft.world.ChunkPosition> out = new java.util.ArrayList<>(positions.size());
            for (var p : positions) out.add(new legacyconnector.v1_7_10.net.minecraft.world.ChunkPosition((p.x << 4) + 8, 64, (p.z << 4) + 8));
            return out;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
