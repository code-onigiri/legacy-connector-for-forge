package legacyconnector.v1_12_2.paulscode.sound.libraries;

import java.nio.IntBuffer;
import legacyconnector.v1_12_2.paulscode.sound.Channel;

/**
 * An OpenAL channel: {@link #ALSource} holds the OpenAL source name of the game's channel that plays the attached source, so mods can set
 * OpenAL properties and EFX filters on the real sound (0 until the engine has given the sound a channel).
 */
public class ChannelLWJGLOpenAL extends Channel {
    public IntBuffer ALSource;
    public int ALformat;
    public int sampleRate;
    public float millisPreviouslyPlayed;

    public ChannelLWJGLOpenAL(int type, IntBuffer src) {
        super(type);
        this.ALSource = src != null ? src : java.nio.ByteBuffer.allocateDirect(4).order(java.nio.ByteOrder.nativeOrder()).asIntBuffer();
    }

    @Override
    public String getClassName() {
        return "ChannelLWJGLOpenAL";
    }
}
