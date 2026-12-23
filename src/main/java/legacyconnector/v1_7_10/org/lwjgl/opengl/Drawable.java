package legacyconnector.v1_7_10.org.lwjgl.opengl;

import legacyconnector.v1_7_10.org.lwjgl.LWJGLException;

/** Legacy {@code org.lwjgl.opengl.Drawable} (not in LWJGL 3): something with an OpenGL context; {@link Display#getDrawable} is the window. */
public interface Drawable {
    boolean isCurrent() throws LWJGLException;

    void makeCurrent() throws LWJGLException;

    void releaseContext() throws LWJGLException;

    void destroy();
}
