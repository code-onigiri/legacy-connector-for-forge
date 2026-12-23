package dev.modding.legacyconnector.compat.jdk;

import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicInteger;
import dev.modding.legacyconnector.core.glsl.LegacyPrograms;

/**
 * Legacy shader entry points ({@code GL20}, {@code ARBShaderObjects}, {@code ARBVertexShader}; the loader redirects the calls here).
 * 1.7.10 and 1.12.2 mods write GLSL for the fixed-function pipeline (gl_Vertex, gl_ModelViewMatrix) which the modern core profile cannot
 * compile as it is, and set shaders up on loading threads that have no OpenGL context, where a driver call would abort the JVM.
 * Shader objects are therefore virtual ({@link LegacyPrograms}): ids that never reach the driver, sources translated to GLSL 1.50 when
 * a program links, the real program made on the render thread when a draw uses it. A program that does not translate or compile
 * reports the failure through the legacy query calls and stays unshaded. With {@code render.legacyShaders} off the old behaviour
 * remains: every call succeeds and nothing is applied.
 */
public final class GlCompat {
    private static final AtomicInteger NEXT = new AtomicInteger(0x30000000);
    private GlCompat() {}

    private static boolean on() {
        return LegacyPrograms.enabled();
    }

    private static String decode(ByteBuffer b) {
        if (b == null) return "";
        byte[] bytes = new byte[b.remaining()];
        b.duplicate().get(bytes);
        int end = bytes.length;
        while (end > 0 && bytes[end - 1] == 0) end--; // LWJGL 2 callers often pass a zero-terminated buffer
        return new String(bytes, 0, end, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static String clip(String s, int max) {
        return max > 0 && s.length() > max ? s.substring(0, max) : s;
    }

    public static int glCreateShader(int type) {
        return LegacyPrograms.createShader(type);
    }

    public static void glShaderSource(int shader, ByteBuffer source) {
        LegacyPrograms.shaderSource(shader, decode(source));
    }

    public static void glShaderSource(int shader, CharSequence source) {
        LegacyPrograms.shaderSource(shader, source);
    }

    public static void glCompileShader(int shader) {
        LegacyPrograms.compileShader(shader);
    }

    /** Status and other queries of a shader or a program object (their ids come from one counter). */
    public static int glGetShader(int object, int pname) {
        return LegacyPrograms.objectParam(object, pname);
    }

    public static int glGetShaderi(int shader, int pname) {
        return glGetShader(shader, pname);
    }

    public static int glGetProgrami(int program, int pname) {
        return glGetShader(program, pname);
    }

    public static void glGetShaderiv(int shader, int pname, java.nio.IntBuffer out) {
        out.put(out.position(), glGetShader(shader, pname));
    }

    public static void glGetProgramiv(int program, int pname, java.nio.IntBuffer out) {
        out.put(out.position(), glGetShader(program, pname));
    }

    /** LWJGL 2's {@code glGetActiveUniform(program, index, maxLength)}: the name of the index-th uniform. */
    public static String glGetActiveUniform(int program, int index, int maxLength) {
        return clip(LegacyPrograms.activeUniformName(program, index), maxLength);
    }

    /** The LWJGL 2 form that returns size and type in one buffer (size at its position, type after it). */
    public static String glGetActiveUniform(int program, int index, int maxLength, java.nio.IntBuffer sizeAndType) {
        if (sizeAndType != null && sizeAndType.remaining() >= 2) {
            sizeAndType.put(sizeAndType.position(), LegacyPrograms.activeUniformSize(program, index));
            sizeAndType.put(sizeAndType.position() + 1, LegacyPrograms.activeUniformType(program, index));
        }
        return clip(LegacyPrograms.activeUniformName(program, index), maxLength);
    }

    public static String glGetShaderInfoLog(int shader, int maxLength) {
        return clip(LegacyPrograms.objectLog(shader), maxLength);
    }

    public static int glCreateProgram() {
        return LegacyPrograms.createProgram();
    }

    public static void glAttachShader(int program, int shader) {
        LegacyPrograms.attach(program, shader);
    }

    public static void glDetachShader(int program, int shader) {
        LegacyPrograms.detach(program, shader);
    }

    public static void glLinkProgram(int program) {
        LegacyPrograms.link(program);
    }

    public static void glValidateProgram(int program) {
    }

    public static int glGetProgram(int program, int pname) {
        return glGetShader(program, pname);
    }

    public static String glGetProgramInfoLog(int program, int maxLength) {
        return clip(LegacyPrograms.objectLog(program), maxLength);
    }

    public static void glUseProgram(int program) {
        LegacyPrograms.use(program);
    }

    public static void glDeleteShader(int shader) {
        LegacyPrograms.deleteShader(shader);
    }

    public static void glDeleteProgram(int program) {
        LegacyPrograms.deleteProgram(program);
    }

    public static int glGetUniformLocation(int program, CharSequence name) {
        return LegacyPrograms.uniformLocation(program, name);
    }

    public static void glBindAttribLocation(int program, int index, CharSequence name) {
        LegacyPrograms.bindAttrib(program, index, name);
    }

    public static void glBindAttribLocationARB(int program, int index, CharSequence name) {
        LegacyPrograms.bindAttrib(program, index, name);
    }

    public static int glGetUniformLocation(int program, ByteBuffer name) {
        return LegacyPrograms.uniformLocation(program, decode(name).strip().replace("\0", ""));
    }

    public static void glBindAttribLocation(int program, int index, ByteBuffer name) {
        LegacyPrograms.bindAttrib(program, index, decode(name).strip().replace("\0", ""));
    }

    public static int glGetAttribLocation(int program, ByteBuffer name) {
        return LegacyPrograms.attribLocation(program, decode(name).strip().replace("\0", ""));
    }

    public static int glGetAttribLocation(int program, CharSequence name) {
        return LegacyPrograms.attribLocation(program, name);
    }

    public static int glGetAttribLocationARB(int program, CharSequence name) {
        return LegacyPrograms.attribLocation(program, name);
    }

    // ARB_shader_objects spellings of the same calls.
    public static int glCreateShaderObjectARB(int type) {
        return glCreateShader(type);
    }

    public static void glShaderSourceARB(int shader, ByteBuffer source) {
        glShaderSource(shader, source);
    }

    public static void glShaderSourceARB(int shader, CharSequence source) {
        glShaderSource(shader, source);
    }

    public static void glCompileShaderARB(int shader) {
        glCompileShader(shader);
    }

    public static int glGetObjectParameteriARB(int object, int pname) {
        return glGetShader(object, pname);
    }

    public static String glGetInfoLogARB(int object, int maxLength) {
        return clip(LegacyPrograms.objectLog(object), maxLength);
    }

    public static int glCreateProgramObjectARB() {
        return glCreateProgram();
    }

    public static void glAttachObjectARB(int program, int shader) {
        glAttachShader(program, shader);
    }

    public static void glLinkProgramARB(int program) {
        glLinkProgram(program);
    }

    public static void glValidateProgramARB(int program) {
    }

    public static void glUseProgramObjectARB(int program) {
        glUseProgram(program);
    }

    public static void glDeleteObjectARB(int object) {
        if (LegacyPrograms.isShader(object)) glDeleteShader(object);
        else glDeleteProgram(object);
    }

    public static int glGetUniformLocationARB(int program, CharSequence name) {
        return glGetUniformLocation(program, name);
    }

    public static void glDetachObjectARB(int program, int shader) {
        glDetachShader(program, shader);
    }

    // The rest of what mods call around shaders (OpenMods, CoFH, Mystcraft): virtual too, and never a driver call from a loading thread.
    // User vertex attributes are recorded (UserAttributes) and carried into the draws that name them while a program is bound.
    public static void glEnableVertexAttribArray(int index) {
        dev.modding.legacyconnector.core.glsl.UserAttributes.enable(index, true);
    }

    public static void glDisableVertexAttribArray(int index) {
        dev.modding.legacyconnector.core.glsl.UserAttributes.enable(index, false);
    }

    public static void glEnableVertexAttribArrayARB(int index) {
        glEnableVertexAttribArray(index);
    }

    public static void glDisableVertexAttribArrayARB(int index) {
        glDisableVertexAttribArray(index);
    }

    public static void glVertexAttribPointer(int index, int size, int type, boolean normalized, int stride, long offset) {
        dev.modding.legacyconnector.core.glsl.UserAttributes.pointer(index, size, type, normalized, stride, offset);
    }

    public static void glVertexAttribPointerARB(int index, int size, int type, boolean normalized, int stride, long offset) {
        glVertexAttribPointer(index, size, type, normalized, stride, offset);
    }

    public static void glVertexAttrib4fARB(int index, float x, float y, float z, float w) {
        dev.modding.legacyconnector.core.glsl.UserAttributes.constant(index, x, y, z, w);
    }

    public static void glVertexAttrib4f(int index, float x, float y, float z, float w) {
        dev.modding.legacyconnector.core.glsl.UserAttributes.constant(index, x, y, z, w);
    }

    public static void glVertexAttrib3f(int index, float x, float y, float z) {
        dev.modding.legacyconnector.core.glsl.UserAttributes.constant(index, x, y, z, 1f);
    }

    public static void glVertexAttrib2f(int index, float x, float y) {
        dev.modding.legacyconnector.core.glsl.UserAttributes.constant(index, x, y, 0f, 1f);
    }

    public static void glVertexAttrib1f(int index, float x) {
        dev.modding.legacyconnector.core.glsl.UserAttributes.constant(index, x, 0f, 0f, 1f);
    }

    public static void glVertexAttribDivisor(int index, int divisor) {
        dev.modding.legacyconnector.core.glsl.UserAttributes.divisor(index, divisor);
    }

    public static void glDrawArraysInstanced(int mode, int first, int count, int primcount) {
        int[] idx = new int[Math.max(0, count)];
        for (int i = 0; i < idx.length; i++) idx[i] = first + i;
        dev.modding.legacyconnector.core.glsl.UserAttributes.draw(mode, idx, primcount);
    }

    public static void glDrawElementsInstanced(int mode, int count, int type, long offset, int primcount) {
        dev.modding.legacyconnector.core.glsl.UserAttributes.draw(mode, dev.modding.legacyconnector.v1_7_10.client.ClientArrays.indicesOf(count, type, offset), primcount);
    }

    /** EXT_framebuffer_object: the status check of a framebuffer that was never created reads as complete. */
    public static int glCheckFramebufferStatusEXT(int target) {
        return 36053;
    }

    public static int glGenVertexArraysARB() {
        return dev.modding.legacyconnector.core.glsl.UserAttributes.genVertexArray();
    }

    public static void glGenVertexArraysARB(java.nio.IntBuffer out) {
        for (int i = out.position(); i < out.limit(); i++) out.put(i, glGenVertexArraysARB());
    }

    public static void glDeleteVertexArraysARB(int array) {
        dev.modding.legacyconnector.core.glsl.UserAttributes.deleteVertexArray(array);
    }

    public static void glDeleteVertexArraysARB(java.nio.IntBuffer arrays) {
        for (int i = arrays.position(); i < arrays.limit(); i++) glDeleteVertexArraysARB(arrays.get(i));
    }

    public static boolean glIsVertexArrayARB(int array) {
        return dev.modding.legacyconnector.core.glsl.UserAttributes.isVertexArray(array);
    }

    public static void glBindVertexArrayARB(int array) {
        dev.modding.legacyconnector.core.glsl.UserAttributes.bindVertexArray(array);
    }

    public static void glGenQueriesARB(java.nio.IntBuffer ids) {
        for (int i = ids.position(); i < ids.limit(); i++) ids.put(i, NEXT.getAndIncrement());
    }

    public static void glDeleteQueriesARB(java.nio.IntBuffer ids) {
    }

    // Reads of shader state (LibrarianLib, bbs, fluxloading): the buffers keep what the caller put in them (zeros from a fresh buffer).
    public static int glGetActiveUniformSize(int program, int index) {
        return LegacyPrograms.activeUniformSize(program, index);
    }

    public static int glGetActiveUniformType(int program, int index) {
        return LegacyPrograms.activeUniformType(program, index);
    }

    public static void glGetUniformf(int program, int location, java.nio.FloatBuffer out) {
    }

    public static void glGetUniformi(int program, int location, java.nio.IntBuffer out) {
    }

    public static void glGetVertexAttribf(int index, int pname, java.nio.FloatBuffer out) {
    }

    public static void glGetVertexAttribi(int index, int pname, java.nio.IntBuffer out) {
    }

    public static void glVertexAttribPointerBuffer(int index, int size, boolean normalized, int stride, java.nio.FloatBuffer data) {
        dev.modding.legacyconnector.core.glsl.UserAttributes.pointerClient(index, size, normalized, stride, data);
    }

    public static void glVertexAttribPointerBuffer(int index, int size, boolean normalized, int stride, java.nio.DoubleBuffer data) {
        if (data == null) return;
        java.nio.ByteBuffer raw = attributeBytes(data.remaining() * 8L);
        raw.asDoubleBuffer().put(data.duplicate());
        glVertexAttribPointerBuffer(index, size, 0x140A, normalized, stride, raw);
    }

    public static void glVertexAttribPointerBuffer(int index, int size, boolean unsigned, boolean normalized, int stride, java.nio.ByteBuffer data) {
        glVertexAttribPointerBuffer(index, size, unsigned ? 0x1401 : 0x1400, normalized, stride, data);
    }

    public static void glVertexAttribPointerBuffer(int index, int size, boolean unsigned, boolean normalized, int stride, java.nio.ShortBuffer data) {
        if (data == null) return;
        java.nio.ByteBuffer raw = attributeBytes(data.remaining() * 2L);
        raw.asShortBuffer().put(data.duplicate());
        glVertexAttribPointerBuffer(index, size, unsigned ? 0x1403 : 0x1402, normalized, stride, raw);
    }

    public static void glVertexAttribPointerBuffer(int index, int size, boolean unsigned, boolean normalized, int stride, java.nio.IntBuffer data) {
        if (data == null) return;
        java.nio.ByteBuffer raw = attributeBytes(data.remaining() * 4L);
        raw.asIntBuffer().put(data.duplicate());
        glVertexAttribPointerBuffer(index, size, unsigned ? 0x1405 : 0x1404, normalized, stride, raw);
    }

    /** The form that names the component type: the bytes are read in the order the machine has, as GL did. */
    public static void glVertexAttribPointerBuffer(int index, int size, int type, boolean normalized, int stride, java.nio.ByteBuffer data) {
        dev.modding.legacyconnector.core.glsl.UserAttributes.pointerClient(index, size, type, normalized, stride, data);
    }

    private static java.nio.ByteBuffer attributeBytes(long length) {
        return java.nio.ByteBuffer.allocate(Math.toIntExact(length)).order(java.nio.ByteOrder.nativeOrder());
    }

    // Uniform uploads: they apply to the program bound now (LegacyPrograms keeps the values until a draw applies the program).
    public static void glUniform1fARB(int a0, float a1) {
        LegacyPrograms.uniformF(a0, 1, a1);
    }

    public static void glUniform1f(int a0, float a1) {
        LegacyPrograms.uniformF(a0, 1, a1);
    }

    public static void glUniform1iARB(int a0, int a1) {
        LegacyPrograms.uniformI(a0, 1, a1);
    }

    public static void glUniform1i(int a0, int a1) {
        LegacyPrograms.uniformI(a0, 1, a1);
    }

    public static void glUniform1ARBvf(int a0, java.nio.FloatBuffer a1) {
        LegacyPrograms.uniformFv(a0, 1, a1);
    }

    public static void glUniform1vf(int a0, java.nio.FloatBuffer a1) {
        LegacyPrograms.uniformFv(a0, 1, a1);
    }

    public static void glUniform1ARBvi(int a0, java.nio.IntBuffer a1) {
        LegacyPrograms.uniformIv(a0, 1, a1);
    }

    public static void glUniform1vi(int a0, java.nio.IntBuffer a1) {
        LegacyPrograms.uniformIv(a0, 1, a1);
    }

    public static void glUniform2fARB(int a0, float a1, float a2) {
        LegacyPrograms.uniformF(a0, 2, a1, a2);
    }

    public static void glUniform2f(int a0, float a1, float a2) {
        LegacyPrograms.uniformF(a0, 2, a1, a2);
    }

    public static void glUniform2iARB(int a0, int a1, int a2) {
        LegacyPrograms.uniformI(a0, 2, a1, a2);
    }

    public static void glUniform2i(int a0, int a1, int a2) {
        LegacyPrograms.uniformI(a0, 2, a1, a2);
    }

    public static void glUniform2ARBvf(int a0, java.nio.FloatBuffer a1) {
        LegacyPrograms.uniformFv(a0, 2, a1);
    }

    public static void glUniform2vf(int a0, java.nio.FloatBuffer a1) {
        LegacyPrograms.uniformFv(a0, 2, a1);
    }

    public static void glUniform2ARBvi(int a0, java.nio.IntBuffer a1) {
        LegacyPrograms.uniformIv(a0, 2, a1);
    }

    public static void glUniform2vi(int a0, java.nio.IntBuffer a1) {
        LegacyPrograms.uniformIv(a0, 2, a1);
    }

    public static void glUniform3fARB(int a0, float a1, float a2, float a3) {
        LegacyPrograms.uniformF(a0, 3, a1, a2, a3);
    }

    public static void glUniform3f(int a0, float a1, float a2, float a3) {
        LegacyPrograms.uniformF(a0, 3, a1, a2, a3);
    }

    public static void glUniform3iARB(int a0, int a1, int a2, int a3) {
        LegacyPrograms.uniformI(a0, 3, a1, a2, a3);
    }

    public static void glUniform3i(int a0, int a1, int a2, int a3) {
        LegacyPrograms.uniformI(a0, 3, a1, a2, a3);
    }

    public static void glUniform3ARBvf(int a0, java.nio.FloatBuffer a1) {
        LegacyPrograms.uniformFv(a0, 3, a1);
    }

    public static void glUniform3vf(int a0, java.nio.FloatBuffer a1) {
        LegacyPrograms.uniformFv(a0, 3, a1);
    }

    public static void glUniform3ARBvi(int a0, java.nio.IntBuffer a1) {
        LegacyPrograms.uniformIv(a0, 3, a1);
    }

    public static void glUniform3vi(int a0, java.nio.IntBuffer a1) {
        LegacyPrograms.uniformIv(a0, 3, a1);
    }

    public static void glUniform4fARB(int a0, float a1, float a2, float a3, float a4) {
        LegacyPrograms.uniformF(a0, 4, a1, a2, a3, a4);
    }

    public static void glUniform4f(int a0, float a1, float a2, float a3, float a4) {
        LegacyPrograms.uniformF(a0, 4, a1, a2, a3, a4);
    }

    public static void glUniform4iARB(int a0, int a1, int a2, int a3, int a4) {
        LegacyPrograms.uniformI(a0, 4, a1, a2, a3, a4);
    }

    public static void glUniform4i(int a0, int a1, int a2, int a3, int a4) {
        LegacyPrograms.uniformI(a0, 4, a1, a2, a3, a4);
    }

    public static void glUniform4ARBvf(int a0, java.nio.FloatBuffer a1) {
        LegacyPrograms.uniformFv(a0, 4, a1);
    }

    public static void glUniform4vf(int a0, java.nio.FloatBuffer a1) {
        LegacyPrograms.uniformFv(a0, 4, a1);
    }

    public static void glUniform4ARBvi(int a0, java.nio.IntBuffer a1) {
        LegacyPrograms.uniformIv(a0, 4, a1);
    }

    public static void glUniform4vi(int a0, java.nio.IntBuffer a1) {
        LegacyPrograms.uniformIv(a0, 4, a1);
    }

    public static void glUniformMatrix2ARB(int a0, boolean a1, java.nio.FloatBuffer a2) {
        LegacyPrograms.uniformMatrix(a0, 2, a1, a2);
    }

    public static void glUniformMatrix2(int a0, boolean a1, java.nio.FloatBuffer a2) {
        LegacyPrograms.uniformMatrix(a0, 2, a1, a2);
    }

    public static void glUniformMatrix3ARB(int a0, boolean a1, java.nio.FloatBuffer a2) {
        LegacyPrograms.uniformMatrix(a0, 3, a1, a2);
    }

    public static void glUniformMatrix3(int a0, boolean a1, java.nio.FloatBuffer a2) {
        LegacyPrograms.uniformMatrix(a0, 3, a1, a2);
    }

    public static void glUniformMatrix4ARB(int a0, boolean a1, java.nio.FloatBuffer a2) {
        LegacyPrograms.uniformMatrix(a0, 4, a1, a2);
    }

    public static void glUniformMatrix4(int a0, boolean a1, java.nio.FloatBuffer a2) {
        LegacyPrograms.uniformMatrix(a0, 4, a1, a2);
    }

    /** LWJGL 2's Util.translateGLErrorString: the name of a GL error code. */
    public static String translateGLErrorString(int error) {
        return switch (error) {
            case 0 -> "No error";
            case 0x0500 -> "Invalid enum";
            case 0x0501 -> "Invalid value";
            case 0x0502 -> "Invalid operation";
            case 0x0503 -> "Stack overflow";
            case 0x0504 -> "Stack underflow";
            case 0x0505 -> "Out of memory";
            case 0x0506 -> "Invalid framebuffer operation";
            default -> null;
        };
    }

    /**
     * LWJGL 2's Util.checkGLError threw an OpenGLException on a pending GL error. The core profile reports errors the legacy code's
     * emulated calls never cause in 1.7.10, so the error is read (and cleared) but not thrown.
     */
    public static void checkGLError() {
        if (com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()) org.lwjgl.opengl.GL11C.glGetError();
    }
}
