package legacyconnector.v1_12_2.org.lwjgl.opengl;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/** Legacy {@code org.lwjgl.opengl.ARBBufferObject} (not in LWJGL 3): the buffer objects of {@link GL15} under their extension names. */
public class ARBBufferObject {
    public static final int GL_STREAM_DRAW_ARB = 0x88E0;
    public static final int GL_STREAM_READ_ARB = 0x88E1;
    public static final int GL_STREAM_COPY_ARB = 0x88E2;
    public static final int GL_STATIC_DRAW_ARB = 0x88E4;
    public static final int GL_STATIC_READ_ARB = 0x88E5;
    public static final int GL_STATIC_COPY_ARB = 0x88E6;
    public static final int GL_DYNAMIC_DRAW_ARB = 0x88E8;
    public static final int GL_DYNAMIC_READ_ARB = 0x88E9;
    public static final int GL_DYNAMIC_COPY_ARB = 0x88EA;
    public static final int GL_READ_ONLY_ARB = 0x88B8;
    public static final int GL_WRITE_ONLY_ARB = 0x88B9;
    public static final int GL_READ_WRITE_ARB = 0x88BA;

    protected ARBBufferObject() {
    }

    public static int glGenBuffersARB() {
        return GL15.glGenBuffers();
    }

    public static void glGenBuffersARB(IntBuffer buffers) {
        GL15.glGenBuffers(buffers);
    }

    public static void glDeleteBuffersARB(int buffer) {
        GL15.glDeleteBuffers(buffer);
    }

    public static void glDeleteBuffersARB(IntBuffer buffers) {
        GL15.glDeleteBuffers(buffers);
    }

    public static void glBindBufferARB(int target, int buffer) {
        GL15.glBindBuffer(target, buffer);
    }

    public static void glBufferDataARB(int target, long size, int usage) {
        GL15.glBufferData(target, size, usage);
    }

    public static void glBufferDataARB(int target, ByteBuffer data, int usage) {
        GL15.glBufferData(target, data, usage);
    }

    public static void glBufferDataARB(int target, FloatBuffer data, int usage) {
        GL15.glBufferData(target, data, usage);
    }

    public static void glBufferDataARB(int target, IntBuffer data, int usage) {
        GL15.glBufferData(target, data, usage);
    }
}
