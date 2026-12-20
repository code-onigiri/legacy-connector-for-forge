package dev.modding.legacyconnector.compat.jade;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Test runs only (the screenshot test in a development game). Jade checks, in a development environment only ({@code FMLEnvironment.production}
 * false), that every plugin config key has a translation, the first time the title screen opens, and throws an {@code AssertionError} for a
 * plugin of another mod that has none (Pipez 1.20.1 has none for its pipe key). The error surfaces in the first resource reload's completion,
 * so Minecraft rolls the resource packs back and runs the whole reload a second time: about a minute in a big pack, and the test screens wait
 * for it. A production game never runs the check, so marking it done keeps the test run like a real client.
 */
public final class JadeDevCheck {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Screenshots");

    private JadeDevCheck() {}

    public static void skipInTestRun() {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("jade")) return;
        try {
            Class<?> client = Class.forName("snownee.jade.JadeClient", false, JadeDevCheck.class.getClassLoader());
            var f = client.getDeclaredField("translationChecked");
            f.setAccessible(true);
            f.setBoolean(null, true);
            LOG.info("Test run: Jade's development-only translation check is marked done (a production game never runs it)");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.info("Test run: Jade's development-only translation check stays on ({})", e.toString());
        }
    }
}
