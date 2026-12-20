package legacyconnector.v1_7_10.cpw.mods.fml.common;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import legacyconnector.v1_7_10.cpw.mods.fml.relauncher.Side;

/**
 * FML 1.7.10's language adapter: {@code @Mod(modLanguageAdapter = "...")} names a class that constructs the mod object and sets its
 * {@code @SidedProxy} fields (Kotlin {@code object} mods: ASJCore's KotlinAdapter, Forgelin). The platform calls it as FML's
 * FMLModContainer and ProxyInjector did.
 */
public interface ILanguageAdapter {
    Object getNewInstance(FMLModContainer container, Class<?> objectClass, ClassLoader classLoader, Method factoryMarkedAnnotation) throws Exception;

    boolean supportsStatics();

    void setProxy(Field target, Class<?> proxyTarget, Object proxy) throws IllegalArgumentException, IllegalAccessException, NoSuchFieldException, SecurityException;

    void setInternalProxies(ModContainer mod, Side side, ClassLoader loader);

    /** FML's adapter for Java mods: a new instance (or the factory method's), proxies set on the field as is. */
    class JavaAdapter implements ILanguageAdapter {
        @Override
        public Object getNewInstance(FMLModContainer container, Class<?> objectClass, ClassLoader classLoader, Method factoryMarkedAnnotation) throws Exception {
            if (factoryMarkedAnnotation != null) return factoryMarkedAnnotation.invoke(null);
            var ctor = objectClass.getDeclaredConstructor();
            ctor.setAccessible(true);
            return ctor.newInstance();
        }

        @Override
        public boolean supportsStatics() {
            return false;
        }

        @Override
        public void setProxy(Field target, Class<?> proxyTarget, Object proxy) throws IllegalArgumentException, IllegalAccessException {
            target.setAccessible(true);
            // FML's Java adapter: static fields only (the class object was never an instance of the field's class)
            if (!Modifier.isStatic(target.getModifiers())) throw new IllegalArgumentException("@SidedProxy field " + target + " is not static");
            target.set(null, proxy);
        }

        @Override
        public void setInternalProxies(ModContainer mod, Side side, ClassLoader loader) {
        }
    }

    /** FML's adapter for Scala objects: the {@code MODULE$} singleton. */
    class ScalaAdapter implements ILanguageAdapter {
        @Override
        public Object getNewInstance(FMLModContainer container, Class<?> objectClass, ClassLoader classLoader, Method factoryMarkedAnnotation) throws Exception {
            Class<?> module = Class.forName(objectClass.getName() + "$", true, classLoader);
            return module.getField("MODULE$").get(null);
        }

        @Override
        public boolean supportsStatics() {
            return false;
        }

        @Override
        public void setProxy(Field target, Class<?> proxyTarget, Object proxy) throws IllegalArgumentException, IllegalAccessException {
            target.setAccessible(true);
            if (Modifier.isStatic(target.getModifiers())) {
                target.set(null, proxy);
                return;
            }
            // as FML: the field is on the object's singleton, Foo$.MODULE$ (the proxy may be declared in Foo or in Foo$)
            Object module = dev.modding.legacyconnector.v1_7_10.Platform1710.scalaModule(proxyTarget);
            if (module == null) throw new IllegalArgumentException("no Scala object singleton for " + proxyTarget.getName());
            target.set(module, proxy);
        }

        @Override
        public void setInternalProxies(ModContainer mod, Side side, ClassLoader loader) {
        }
    }
}
