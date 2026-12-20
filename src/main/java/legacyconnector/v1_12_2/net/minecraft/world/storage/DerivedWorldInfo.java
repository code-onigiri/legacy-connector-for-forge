package legacyconnector.v1_12_2.net.minecraft.world.storage;

/** 1.12.2 world info of a secondary dimension: reads through to the overworld's info; its setters change nothing. */
public class DerivedWorldInfo extends WorldInfo {
    private final WorldInfo delegate;

    public DerivedWorldInfo(WorldInfo worldInfoIn) {
        super(worldInfoIn);
        this.delegate = worldInfoIn;
    }

    @Override
    public legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound cloneNBTCompound(legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound nbt) {
        return delegate.cloneNBTCompound(nbt);
    }

    public void setServerInitialized(boolean initializedIn) {
    }

    /*
     * 1.12's DerivedWorldInfo ignored every write: the overworld owns time, weather and spawn. The copy constructor keeps the wrapped
     * info's level, so the inherited setters would write the overworld's real data from a mod dimension's subclass (its own weather
     * starting the overworld's rain).
     */

    @Override
    public void setSpawnX(int x) {
    }

    @Override
    public void setSpawnY(int y) {
    }

    @Override
    public void setSpawnZ(int z) {
    }

    @Override
    public void setWorldTotalTime(long time) {
    }

    @Override
    public void setWorldTime(long time) {
    }

    @Override
    public void setWorldName(String name) {
    }

    @Override
    public void setSaveVersion(int version) {
    }

    @Override
    public void setCleanWeatherTime(int time) {
    }

    @Override
    public void setThundering(boolean value) {
    }

    @Override
    public void setThunderTime(int time) {
    }

    @Override
    public void setRaining(boolean value) {
    }

    @Override
    public void setRainTime(int time) {
    }

    @Override
    public void setMapFeaturesEnabled(boolean enabled) {
    }

    @Override
    public void setGameType(legacyconnector.v1_12_2.net.minecraft.world.GameType type) {
    }

    @Override
    public void setHardcore(boolean value) {
    }

    @Override
    public void setTerrainType(legacyconnector.v1_12_2.net.minecraft.world.WorldType type) {
    }

    @Override
    public void setAllowCommands(boolean allow) {
    }

    @Override
    public void setDifficulty(legacyconnector.v1_12_2.net.minecraft.world.EnumDifficulty value) {
    }

    @Override
    public void setDifficultyLocked(boolean locked) {
    }

    public void setSpawn(legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos spawnPoint) {
    }
}
