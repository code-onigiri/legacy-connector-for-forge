package legacyconnector.v1_12_2.paulscode.sound.libraries;

import legacyconnector.v1_12_2.paulscode.sound.Channel;
import legacyconnector.v1_12_2.paulscode.sound.FilenameURL;
import legacyconnector.v1_12_2.paulscode.sound.Library;
import legacyconnector.v1_12_2.paulscode.sound.Source;
import legacyconnector.v1_12_2.paulscode.sound.SoundSystemException;

/** The OpenAL library, as 1.12 ran it: its sources are OpenAL sources whose channels carry the OpenAL source of the game's channel. */
public class LibraryLWJGLOpenAL extends Library {
    public LibraryLWJGLOpenAL() throws SoundSystemException {
    }

    @Override
    protected Channel createChannel(int type) {
        return new ChannelLWJGLOpenAL(type, null);
    }

    @Override
    protected Source mcc$newSource(boolean priority, boolean toStream, boolean toLoop, String name, FilenameURL file, float x, float y, float z,
            int attModel, float distOrRoll, boolean temporary) {
        return new SourceLWJGLOpenAL(null, null, priority, toStream, toLoop, name, file, null, x, y, z, attModel, distOrRoll, temporary);
    }

    public static boolean libraryCompatible() {
        return true;
    }

    public static boolean alPitchSupported() {
        return true;
    }

    public static String getTitle() {
        return "LWJGL OpenAL (game sound engine)";
    }

    public static String getDescription() {
        return "OpenAL sources played by the game's sound engine";
    }

    @Override
    public String getClassName() {
        return "LibraryLWJGLOpenAL";
    }
}
