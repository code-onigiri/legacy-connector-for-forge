package dev.modding.legacyconnector.loader.transform;

import org.objectweb.asm.tree.MethodNode;

/**
 * The variables a pass over a method's calls stores arguments in while it converts them. Each call's arguments are stored right before the call and read
 * back at once, so all calls of the method can use the same slots above the method's own. With new slots per call a method that registers hundreds
 * of recipes got thousands of variables: every access past the 256th takes twice the bytes (such a method no longer fitted the 64 KB of a class file)
 * and each run of it a stack frame of that size.
 *
 * <p>Valid only for a pass that goes on behind the call it changed: what it inserts before the call is not looked at again.</p>
 */
final class SpillSlots {
    private final MethodNode method;
    private final int locals, stack;
    private int mostLocals, deepest;

    SpillSlots(MethodNode method) {
        this.method = method;
        locals = mostLocals = method.maxLocals;
        stack = deepest = method.maxStack;
    }

    /** Before a call is changed: the slots of the call before are free again. */
    void next() {
        mostLocals = Math.max(mostLocals, method.maxLocals);
        deepest = Math.max(deepest, method.maxStack);
        method.maxLocals = locals;
        method.maxStack = stack;
    }

    /** After the last call: the method's maxima are what the largest call needed. */
    void close() {
        method.maxLocals = Math.max(mostLocals, method.maxLocals);
        method.maxStack = Math.max(deepest, method.maxStack);
    }
}
