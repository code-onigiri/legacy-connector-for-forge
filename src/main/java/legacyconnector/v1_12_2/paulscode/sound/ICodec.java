package legacyconnector.v1_12_2.paulscode.sound;

import java.net.URL;
import javax.sound.sampled.AudioFormat;

/** A decoder of one audio format (paulscode picks it by file extension, SoundSystemConfig.setCodec). */
public interface ICodec extends legacyconnector.v1_7_10.paulscode.sound.ICodec {
    @Override
    SoundBuffer read();

    @Override
    SoundBuffer readAll();
}
