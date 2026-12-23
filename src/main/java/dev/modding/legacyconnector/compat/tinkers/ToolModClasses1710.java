package dev.modding.legacyconnector.compat.tinkers;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.GeneratorAdapter;

/**
 * Compat label, keyed by mod id {@code tconstruct}: subclasses of the 1.7.10 mod's extension classes ({@code ActiveToolMod}, {@code ItemModifier}),
 * which are not on this project's class path. Each overridden method calls a public static method that takes the same arguments, or the object first.
 */
final class ToolModClasses1710 {
    private ToolModClasses1710() {}

    /**
     * An instance of a new subclass of {@code base}, made with its first constructor.
     *
     * @param methods base method name to the name of the static method of {@code hooks} with as many parameters
     * @param argument what the constructor's string parameter gets, if it has one; arrays are empty, numbers 0
     */
    static Object create(String simpleName, Class<?> base, Class<?> hooks, Map<String, String> methods, String argument) throws ReflectiveOperationException {
        Class<?>[] types = base.getDeclaredConstructors()[0].getParameterTypes();
        Object[] arguments = new Object[types.length];
        for (int i = 0; i < types.length; i++) {
            arguments[i] = types[i] == String.class ? argument : types[i].isArray() ? java.lang.reflect.Array.newInstance(types[i].getComponentType(), 0)
                    : types[i].isPrimitive() ? java.lang.reflect.Array.get(java.lang.reflect.Array.newInstance(types[i], 1), 0) : null;
        }
        return subclass(simpleName, base, hooks, methods, types).newInstance(arguments);
    }

    /** The constructor of a new subclass of {@code base} that passes {@code types} on. */
    static java.lang.reflect.Constructor<?> subclass(String simpleName, Class<?> base, Class<?> hooks, Map<String, String> methods, Class<?>... types)
            throws ReflectiveOperationException {
        // not below legacyconnector.: methods of classes there do not count as a mod's overrides
        String name = "legacyconnector_generated/" + simpleName, superName = Type.getInternalName(base);
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V17, Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL | Opcodes.ACC_SUPER, name, null, superName, null);
        String constructor = Type.getConstructorDescriptor(base.getDeclaredConstructor(types));
        GeneratorAdapter init = new GeneratorAdapter(cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", constructor, null, null), Opcodes.ACC_PUBLIC, "<init>", constructor);
        init.visitCode();
        init.loadThis();
        init.loadArgs();
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, superName, "<init>", constructor, false);
        init.returnValue();
        init.endMethod();
        for (var e : methods.entrySet()) {
            int made = 0;
            for (Method m : base.getMethods()) {
                if (!m.getName().equals(e.getKey())) continue;
                Method hook = null;
                for (Method h : hooks.getMethods())
                    if (h.getName().equals(e.getValue()) && Modifier.isStatic(h.getModifiers()) && h.getParameterCount() == m.getParameterCount()) hook = h;
                boolean self = hook == null;
                if (self) for (Method h : hooks.getMethods())
                    if (h.getName().equals(e.getValue()) && Modifier.isStatic(h.getModifiers()) && h.getParameterCount() == m.getParameterCount() + 1
                            && h.getParameterTypes()[0] == Object.class) hook = h;
                if (hook == null) continue;
                String desc = Type.getMethodDescriptor(m);
                GeneratorAdapter g = new GeneratorAdapter(cw.visitMethod(Opcodes.ACC_PUBLIC, m.getName(), desc, null, null), Opcodes.ACC_PUBLIC, m.getName(), desc);
                g.visitCode();
                if (self) g.loadThis();
                g.loadArgs();
                g.visitMethodInsn(Opcodes.INVOKESTATIC, Type.getInternalName(hooks), hook.getName(), Type.getMethodDescriptor(hook), false);
                g.returnValue();
                g.endMethod();
                made++;
            }
            if (made == 0) throw new NoSuchMethodException(base.getName() + "." + e.getKey());
        }
        cw.visitEnd();
        byte[] bytes = cw.toByteArray();
        ClassLoader loader = new ClassLoader(base.getClassLoader()) {
            @Override
            protected Class<?> findClass(String wanted) throws ClassNotFoundException {
                if (!wanted.equals(name.replace('/', '.'))) throw new ClassNotFoundException(wanted);
                return defineClass(wanted, bytes, 0, bytes.length);
            }
        };
        return loader.loadClass(name.replace('/', '.')).getConstructor(types);
    }
}
