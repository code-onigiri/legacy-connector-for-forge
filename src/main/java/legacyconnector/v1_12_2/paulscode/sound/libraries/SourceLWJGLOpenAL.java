package legacyconnector.v1_12_2.paulscode.sound.libraries;

import java.nio.FloatBuffer;
import legacyconnector.v1_12_2.paulscode.sound.FilenameURL;
import legacyconnector.v1_12_2.paulscode.sound.SoundBuffer;
import legacyconnector.v1_12_2.paulscode.sound.Source;

/** An OpenAL source: it is given its OpenAL channel when it plays ({@code channel}, a {@link ChannelLWJGLOpenAL}). */
public class SourceLWJGLOpenAL extends Source {
    public SourceLWJGLOpenAL(FloatBuffer listenerPosition, java.nio.IntBuffer myBuffer, boolean priority, boolean toStream, boolean toLoop,
            String sourcename, FilenameURL filenameURL, SoundBuffer soundBuffer, float x, float y, float z, int attModel, float distOrRoll,
            boolean temporary) {
        super(priority, toStream, toLoop, sourcename, filenameURL, soundBuffer, x, y, z, attModel, distOrRoll, temporary);
    }

    public SourceLWJGLOpenAL(FloatBuffer listenerPosition, java.nio.IntBuffer myBuffer, Source old, SoundBuffer soundBuffer) {
        super(old, soundBuffer);
    }

    @Override
    public String getClassName() {
        return "SourceLWJGLOpenAL";
    }
}
