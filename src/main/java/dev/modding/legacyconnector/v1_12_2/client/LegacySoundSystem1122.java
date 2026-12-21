package dev.modding.legacyconnector.v1_12_2.client;

import java.io.InputStream;
import java.net.URL;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import com.mojang.blaze3d.audio.OggAudioStream;
import net.minecraft.client.sounds.LoopingAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantFloat;

import legacyconnector.v1_12_2.paulscode.sound.Library;
import legacyconnector.v1_12_2.paulscode.sound.ListenerData;
import legacyconnector.v1_12_2.paulscode.sound.Source;
import legacyconnector.v1_12_2.paulscode.sound.SoundSystemConfig;
import legacyconnector.v1_12_2.paulscode.sound.libraries.ChannelLWJGLOpenAL;

/**
 * The client engine behind 1.12's paulscode library ({@link Library.Backend}): a {@link Source} plays as a streamed modern sound that reads
 * the source object every tick (position, volume, gain, pitch, attenuation), so mods that change a source's fields are heard at once. While it
 * plays, the source's channel is a {@link ChannelLWJGLOpenAL} whose ALSource is the OpenAL source of the game's channel (filter mods set EFX
 * properties on it). Only Ogg Vorbis data decodes (the game's decoder); a source the game cannot decode stays silent.
 */
public final class LegacySoundSystem1122 implements Library.Backend {
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Sound");
    private static final ResourceLocation ID = new ResourceLocation("legacyconnector", "legacy_source");

    static {
        Library.mcc$setBackend(new LegacySoundSystem1122());
    }

    private LegacySoundSystem1122() {}

    // ------------------------------------------------------------------ the game's OpenAL source of a playing sound (reflection, cached)
    private static java.lang.reflect.Field engineField, channelsField, sourceField;
    private static boolean reflectionFailed;

    /** Asks the engine for the OpenAL source of the sound's channel; calls back on the render thread (never when it has none). */
    private static void alSourceOf(SoundInstance sound, java.util.function.IntConsumer then) {
        if (reflectionFailed) return;
        try {
            if (engineField == null) {
                engineField = dev.modding.legacyconnector.core.util.SrgReflect.field(net.minecraft.client.sounds.SoundManager.class, "soundEngine");
                engineField.setAccessible(true);
                channelsField = dev.modding.legacyconnector.core.util.SrgReflect.field(net.minecraft.client.sounds.SoundEngine.class, "instanceToChannel");
                channelsField.setAccessible(true);
                sourceField = dev.modding.legacyconnector.core.util.SrgReflect.field(com.mojang.blaze3d.audio.Channel.class, "source");
                sourceField.setAccessible(true);
            }
            Object engine = engineField.get(Minecraft.getInstance().getSoundManager());
            Object handle = ((java.util.Map<?, ?>) channelsField.get(engine)).get(sound);
            if (!(handle instanceof net.minecraft.client.sounds.ChannelAccess.ChannelHandle h)) return;
            h.execute(channel -> {
                try {
                    int id = sourceField.getInt(channel);
                    Minecraft.getInstance().execute(() -> then.accept(id));
                } catch (IllegalAccessException e) {
                    // no source
                }
            });
        } catch (ReflectiveOperationException | RuntimeException e) {
            reflectionFailed = true;
            LOGGER.warn("Legacy sound sources get no OpenAL source name (sound filters on them do nothing): {}", e.toString());
        }
    }

    /**
     * The modern sound playing a source: streams its file and follows the source object every tick.
     *
     * <p>paulscode applied ATTENUATION_LINEAR itself: the source's gain is {@code 1 - distance / distOrRoll} from the listener
     * (0 beyond it), with OpenAL's own rolloff off. OpenAL attenuates only mono sources, so the modern LINEAR type left stereo sources
     * at full volume everywhere (OpenComputers' computer running loop, fans and drive seeks, is stereo and was heard across the world).
     * The gain is computed here the same way, and the engine's attenuation is off.</p>
     */
    private static final class Instance extends AbstractTickableSoundInstance {
        private final Source src;
        private final URL url;
        private boolean askedChannel;

        Instance(Source src, URL url) {
            super(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(ID), SoundSource.RECORDS, RandomSource.create());
            this.src = src;
            this.url = url;
            this.looping = src.toLoop;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.relative = src.attModel == SoundSystemConfig.ATTENUATION_NONE && src.position.x == 0 && src.position.y == 0 && src.position.z == 0;
            sync();
        }

        private float range() {
            return src.attModel == SoundSystemConfig.ATTENUATION_LINEAR && src.distOrRoll > 0 ? src.distOrRoll : 16.0F;
        }

        private void sync() {
            this.x = src.position.x;
            this.y = src.position.y;
            this.z = src.position.z;
            float gain = Math.max(0.0F, src.sourceVolume) * Math.max(0.0F, src.gain) * SoundSystemConfig.getMasterGain();
            this.volume = src.attModel == SoundSystemConfig.ATTENUATION_LINEAR ? gain * linearGain(x, y, z, range()) : gain;
            this.pitch = src.getPitch();
            var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
            if (camera != null && camera.isInitialized()) {
                src.distanceFromListener = (float) camera.getPosition().distanceTo(new net.minecraft.world.phys.Vec3(x, y, z));
            }
        }

        /** Out of range is silence, not the end: the source keeps playing and is heard again when the listener comes back (as in paulscode). */
        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (src.mcc$playing != this) {
                stop();
                return;
            }
            sync();
            if (!askedChannel) {
                askedChannel = true;
                alSourceOf(this, id -> {
                    if (src.mcc$playing != this) return;
                    ChannelLWJGLOpenAL channel = new ChannelLWJGLOpenAL(src.toStream ? SoundSystemConfig.TYPE_STREAMING : SoundSystemConfig.TYPE_NORMAL, null);
                    channel.ALSource.put(0, id);
                    channel.attachedSource = src;
                    src.channel = channel;
                });
            }
        }

        @Override
        public WeighedSoundEvents resolve(net.minecraft.client.sounds.SoundManager manager) {
            this.sound = new Sound(ID.toString(), ConstantFloat.of(1.0F), ConstantFloat.of(1.0F), 1, Sound.Type.FILE, true, false, (int) range());
            return new WeighedSoundEvents(ID, null);
        }

        @Override
        public CompletableFuture<AudioStream> getStream(SoundBufferLibrary soundBuffers, Sound sound, boolean looping) {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    InputStream in = url.openStream();
                    return looping ? new LoopingAudioStream(OggAudioStream::new, in) : new OggAudioStream(in);
                } catch (Exception e) {
                    LOGGER.warn("A legacy sound source could not be played from {}: {}", url, e.toString());
                    throw new java.util.concurrent.CompletionException(e);
                }
            }, net.minecraft.Util.backgroundExecutor());
        }
    }

    /** paulscode's linear gain of a source at x, y, z with range {@code distance}, heard from the camera. */
    static float linearGain(double x, double y, double z, float distance) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        if (camera == null || !camera.isInitialized()) return 1.0F;
        return linearGain(camera.getPosition().distanceTo(new net.minecraft.world.phys.Vec3(x, y, z)), distance);
    }

    /** {@code 1 - distanceFromListener / distOrRoll}, clamped to 0..1, as paulscode's Source.calculateGain did. */
    static float linearGain(double distanceFromListener, float distOrRoll) {
        if (distanceFromListener <= 0.0D) return 1.0F;
        if (distanceFromListener >= distOrRoll) return 0.0F;
        return Math.max(0.0F, Math.min(1.0F, 1.0F - (float) (distanceFromListener / distOrRoll)));
    }

    @Override
    public void play(Source src) {
        if (src == null) return;
        URL url = src.filenameURL == null ? null : src.filenameURL.getURL();
        if (url == null) return;
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (src.mcc$playing instanceof Instance old && mc.getSoundManager().isActive(old)) return;
            Instance inst = new Instance(src, url);
            src.mcc$playing = inst;
            mc.getSoundManager().play(inst);
        });
    }

    @Override
    public void stop(Source src) {
        if (src == null) return;
        Object inst = src.mcc$playing;
        src.mcc$playing = null;
        src.channel = null;
        if (inst instanceof Instance i) Minecraft.getInstance().execute(() -> Minecraft.getInstance().getSoundManager().stop(i));
    }

    @Override
    public boolean playing(Source src) {
        if (src == null || !(src.mcc$playing instanceof Instance inst)) return false;
        boolean active = Minecraft.getInstance().getSoundManager().isActive(inst);
        if (!active && src.channel != null && Minecraft.getInstance().isSameThread()) src.channel = null;
        return active;
    }

    /** The camera as the listener: position, look and up vectors, the look's angle around the vertical. */
    @Override
    public ListenerData listener() {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        if (camera == null || !camera.isInitialized()) return null;
        var p = camera.getPosition();
        var look = camera.getLookVector();
        var up = camera.getUpVector();
        ListenerData data = new ListenerData((float) p.x, (float) p.y, (float) p.z, look.x(), look.y(), look.z(), up.x(), up.y(), up.z(),
                (float) Math.atan2(-look.x(), -look.z()));
        return data;
    }
}
