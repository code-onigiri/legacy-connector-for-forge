package dev.modding.legacyconnector.loader.transform;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Appender;
import org.apache.logging.log4j.core.Filter;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.apache.logging.log4j.core.filter.AbstractFilterable;
import org.apache.logging.log4j.core.filter.CompositeFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Takes log filters and appenders written for Minecraft 1.7.10's log4j (2.0-beta9) out of the game's logging configuration.
 *
 * <p>Legacy coremods run while the layer translates their jars, and some attach a filter or an appender of their own to the
 * root logger there (INpureCore's log interceptor, for one). Those classes implement the {@code Filter} and {@code Appender}
 * interfaces as they were in 2.0-beta9; today's interfaces have more methods ({@code Filter} became a {@code LifeCycle}:
 * {@code start()}, {@code stop()}, ...), which such a class does not have. The first call of a missing one throws
 * {@code AbstractMethodError}: NeoForge reconfigures logging just before the game starts, log4j stops the old configuration
 * with every filter in it, and the launch ends there. Nothing is lost by removing them: they filtered or copied log lines of
 * a game that is not running.
 *
 * <p>The test is exact, not by name: a part is removed when its class leaves a method of the interface it claims abstract.
 */
public final class LegacyLogParts {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");
    private static final Map<Class<?>, Boolean> INCOMPLETE = new ConcurrentHashMap<>();

    private LegacyLogParts() {}

    /** Removes the incomplete filters and appenders from the current logging configuration; returns how many. Never throws. */
    public static int sweep() {
        try {
            return Log4j.sweep();
        } catch (RuntimeException | LinkageError e) { // without log4j-core, or a configuration this cannot walk
            LOG.debug("Legacy Connector: logging configuration not checked for legacy parts: {}", e.toString());
            return 0;
        }
    }

    /** Whether {@code type} lacks an implementation of a public method of {@code contract} (an interface it implements). */
    static boolean incomplete(Class<?> type, Class<?> contract) {
        if (!contract.isAssignableFrom(type) || type.isInterface() || Modifier.isAbstract(type.getModifiers())) return false;
        return INCOMPLETE.computeIfAbsent(type, t -> {
            for (Method m : contract.getMethods()) {
                if (Modifier.isStatic(m.getModifiers())) continue;
                try {
                    if (Modifier.isAbstract(t.getMethod(m.getName(), m.getParameterTypes()).getModifiers())) return true;
                } catch (NoSuchMethodException | LinkageError e) {
                    return true;
                }
            }
            return false;
        });
    }

    /** The log4j-core part, loaded only when sweeping. */
    private static final class Log4j {
        static int sweep() {
            if (!(LogManager.getContext(false) instanceof LoggerContext ctx)) return 0;
            Configuration config = ctx.getConfiguration();
            List<String> removed = new ArrayList<>();
            List<LoggerConfig> loggers = new ArrayList<>(config.getLoggers().values());
            if (!loggers.contains(config.getRootLogger())) loggers.add(config.getRootLogger());
            for (LoggerConfig lc : loggers) {
                filters(lc, removed);
                for (Map.Entry<String, Appender> e : new ArrayList<>(lc.getAppenders().entrySet())) {
                    if (!incomplete(e.getValue().getClass(), Appender.class)) continue;
                    lc.removeAppender(e.getKey());
                    removed.add(e.getValue().getClass().getName());
                }
            }
            for (Map.Entry<String, Appender> e : new ArrayList<>(config.getAppenders().entrySet())) {
                Appender a = e.getValue();
                if (incomplete(a.getClass(), Appender.class)) {
                    config.getAppenders().remove(e.getKey());
                    if (!removed.contains(a.getClass().getName())) removed.add(a.getClass().getName());
                } else if (a instanceof AbstractFilterable f) {
                    filters(f, removed);
                }
            }
            if (config instanceof AbstractFilterable f) filters(f, removed);
            if (removed.isEmpty()) return 0;
            ctx.updateLoggers();
            LOG.info("Legacy Connector: {} log filter(s)/appender(s) written for Minecraft 1.7.10's logging library were taken out of the"
                    + " game's logging (they would stop the launch): {}", removed.size(), removed);
            return removed.size();
        }

        private static void filters(AbstractFilterable holder, List<String> removed) {
            Filter f = holder.getFilter();
            if (f == null) return;
            Filter[] all = f instanceof CompositeFilter c ? c.getFiltersArray() : new Filter[] {f};
            for (Filter one : all) {
                if (one == null || !incomplete(one.getClass(), Filter.class)) continue;
                holder.removeFilter(one);
                removed.add(one.getClass().getName());
            }
        }
    }
}
