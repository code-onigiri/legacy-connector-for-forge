package legacyconnector.v1_7_10.paulscode.sound;

import java.net.URL;
import javax.sound.sampled.AudioFormat;

/** A decoder of one audio format (paulscode picks it by file extension, SoundSystemConfig.setCodec). */
public interface ICodec {
    void reverseByteOrder(boolean b);

    boolean initialize(URL url);

    boolean initialized();

    SoundBuffer read();

    SoundBuffer readAll();

    boolean endOfStream();

    void cleanup();

    AudioFormat getAudioFormat();
}
