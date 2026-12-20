package legacyconnector.v1_12_2.paulscode.sound;

/**
 * A voice of the sound library. Here a channel stands for the modern engine's channel that plays a source: it exists while the source plays
 * ({@link Source#channel}), and its library subclass carries the OpenAL source of that channel.
 */
public class Channel {
    protected Class<?> libraryType = Library.class;
    public int channelType;
    public Source attachedSource;
    public int buffersUnqueued;

    public Channel(int type) {
        this.channelType = type;
    }

    public void cleanup() {
    }

    public boolean preLoadBuffers(java.util.LinkedList<byte[]> bufferList) {
        return true;
    }

    public boolean queueBuffer(byte[] buffer) {
        return false;
    }

    public int feedRawAudioData(byte[] buffer) {
        return 1;
    }

    public int buffersProcessed() {
        return 0;
    }

    public float millisecondsPlayed() {
        return attachedSource == null ? -1.0F : attachedSource.millisecondsPlayed();
    }

    public boolean processBuffer() {
        return false;
    }

    public void setAudioFormat(javax.sound.sampled.AudioFormat format) {
    }

    public void flush() {
    }

    public void close() {
    }

    public void play() {
        if (attachedSource != null) attachedSource.play(this);
    }

    public void pause() {
        if (attachedSource != null) attachedSource.pause();
    }

    public void stop() {
        if (attachedSource != null) attachedSource.stop();
    }

    public void rewind() {
        if (attachedSource != null) attachedSource.rewind();
    }

    public boolean playing() {
        return attachedSource != null && attachedSource.playing();
    }

    public String getClassName() {
        return "Channel";
    }

    protected void message(String message) {
        SoundSystemConfig.getLogger().message(message, 0);
    }

    protected void importantMessage(String message) {
        SoundSystemConfig.getLogger().importantMessage(message, 0);
    }

    protected boolean errorCheck(boolean error, String message) {
        return SoundSystemConfig.getLogger().errorCheck(error, getClassName(), message, 0);
    }

    protected void errorMessage(String message) {
        SoundSystemConfig.getLogger().errorMessage(getClassName(), message, 0);
    }

    protected void printStackTrace(Exception e) {
        SoundSystemConfig.getLogger().printStackTrace(e, 1);
    }
}
