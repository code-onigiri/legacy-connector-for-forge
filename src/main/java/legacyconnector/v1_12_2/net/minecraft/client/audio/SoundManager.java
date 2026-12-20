package legacyconnector.v1_12_2.net.minecraft.client.audio;

/**
 * The sound engine behind the sound handler. Sounds play through the game's engine; 1.12's paulscode sound system ({@code sndSystem}) is
 * emulated for mods that drive raw sources by name: a source made from a URL streams through the game's engine.
 */
public class SoundManager {
    public static final SoundManager mcc$INSTANCE = new SoundManager(SoundHandler.mcc$INSTANCE, null);

    public final SoundHandler sndHandler;

    /** 1.12: true once the sound system started; the game's engine plays sounds when mods run. Mods find it as the one boolean field. */
    public boolean loaded = true;

    /** Restarts the sound engine (mods call it after adding sounds); the modern sound manager reloads its engine. */
    public void reloadSoundSystem() {
        try {
            net.minecraft.client.Minecraft.getInstance().getSoundManager().reload();
        } catch (RuntimeException | LinkageError e) {
            // no client sound engine
        }
    }
    /** The paulscode sound system as mods reach it by reflection (named sources). */
    public final SoundSystemStarterThread sndSystem = new SoundSystemStarterThread();

    /** Phantom: the legacy sounds playing now, by sound (a snapshot of what the game's engine still plays). */
    @Deprecated
    public java.util.Map<ISound, String> invPlayingSounds;

    public static java.util.Map<ISound, String> mcc$get$invPlayingSounds(SoundManager m) {
        if (!net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) return new java.util.HashMap<>();
        return dev.modding.legacyconnector.v1_12_2.client.LegacySounds1122.playing();
    }

    public static void mcc$set$invPlayingSounds(SoundManager m, java.util.Map<ISound, String> value) {
    }

    public SoundManager(SoundHandler handler, legacyconnector.v1_12_2.net.minecraft.client.settings.GameSettings options) {
        this.sndHandler = handler;
    }

    public void playSound(ISound sound) {
        sndHandler.playSound(sound);
    }

    public void playDelayedSound(ISound sound, int delay) {
        sndHandler.playDelayedSound(sound, delay);
    }

    public boolean isSoundPlaying(ISound sound) {
        return sndHandler.isSoundPlaying(sound);
    }

    public void stopSound(ISound sound) {
        sndHandler.stopSound(sound);
    }

    public void stopAllSounds() {
        sndHandler.stopSounds();
    }

    public void pauseAllSounds() {
        sndHandler.pauseSounds();
    }

    public void resumeAllSounds() {
        sndHandler.resumeSounds();
    }

    public void setVolume(legacyconnector.v1_12_2.net.minecraft.util.SoundCategory category, float volume) {
        sndHandler.setSoundLevel(category, volume);
    }

    /** 1.12's paulscode sound system (it extends paulscode's {@code SoundSystem}, which mods cast {@code sndSystem} to): sources by name. */
    public static class SoundSystemStarterThread extends legacyconnector.v1_12_2.paulscode.sound.SoundSystem {
    }
}
