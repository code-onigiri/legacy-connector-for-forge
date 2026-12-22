package dev.modding.legacyconnector.compat.jdk;

import java.io.Serializable;
import java.nio.charset.Charset;
import org.apache.logging.log4j.core.Filter;
import org.apache.logging.log4j.core.Layout;
import org.apache.logging.log4j.core.appender.RandomAccessFileAppender;
import org.apache.logging.log4j.core.appender.RollingRandomAccessFileAppender;
import org.apache.logging.log4j.core.appender.rolling.DefaultRolloverStrategy;
import org.apache.logging.log4j.core.appender.rolling.RolloverStrategy;
import org.apache.logging.log4j.core.appender.rolling.TriggeringPolicy;
import org.apache.logging.log4j.core.appender.rolling.OnStartupTriggeringPolicy;
import org.apache.logging.log4j.core.appender.rolling.action.Action;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.layout.PatternLayout;
import org.apache.logging.log4j.core.pattern.RegexReplacement;

/**
 * log4j 2.0-beta9 (1.7.10) factories that later log4j versions replaced by builders, as mods call them to add a log
 * file of their own (JourneyMap: the NoSuchMethodError made it tell the player that Forge was incompatible). The string
 * arguments are parsed as beta9 did.
 */
public final class Log4jCompat {
    private Log4jCompat() {}

    /** log4j's {@code Loader.getResource}: the given loader, else the context loader, else the one all legacy mods share. */
    public static java.net.URL getResource(String resource, ClassLoader defaultLoader) {
        java.net.URL url = null;
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        if (context != null) url = ResourceCompat.getResource(context, resource);
        if (url == null && defaultLoader != null) url = ResourceCompat.getResource(defaultLoader, resource);
        if (url == null) url = ResourceCompat.getResource(Log4jCompat.class.getClassLoader(), resource);
        return url;
    }

    public static OnStartupTriggeringPolicy createPolicy() {
        return OnStartupTriggeringPolicy.createPolicy(0L);
    }

    public static DefaultRolloverStrategy createStrategy(String max, String min, String fileIndex, String compressionLevel,
            Configuration config) {
        return DefaultRolloverStrategy.createStrategy(max, min, fileIndex, compressionLevel, (Action[]) null, false, config);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static RollingRandomAccessFileAppender createAppender(String fileName, String filePattern, String append, String name,
            String immediateFlush, TriggeringPolicy policy, RolloverStrategy strategy, Layout layout, Filter filter,
            String advertise, String advertiseURI, String ignore, Configuration config) {
        return RollingRandomAccessFileAppender.createAppender(fileName, filePattern, append, name, immediateFlush, null, policy,
                strategy, layout, filter, advertise, advertiseURI, ignore, config);
    }

    public static PatternLayout createLayout(String pattern, Configuration config, RegexReplacement replace, String charsetName,
            String always) {
        PatternLayout.Builder b = PatternLayout.newBuilder().withConfiguration(config).withRegexReplacement(replace)
                .withAlwaysWriteExceptions(always == null || Boolean.parseBoolean(always));
        if (pattern != null) b.withPattern(pattern);
        if (charsetName != null && Charset.isSupported(charsetName)) b.withCharset(Charset.forName(charsetName));
        return b.build();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static RandomAccessFileAppender createAppender(String fileName, String append, String name, String immediateFlush,
            String ignore, Layout layout, Filter filter, String advertise, String advertiseURI, Configuration config) {
        if (name == null || fileName == null) return null;
        RandomAccessFileAppender.Builder b = RandomAccessFileAppender.newBuilder();
        b.setFileName(fileName).setAppend(append == null || Boolean.parseBoolean(append)).setAdvertise(Boolean.parseBoolean(advertise))
                .setAdvertiseURI(advertiseURI);
        b.setImmediateFlush(immediateFlush == null || Boolean.parseBoolean(immediateFlush));
        b.setName(name).setIgnoreExceptions(ignore == null || Boolean.parseBoolean(ignore)).setConfiguration(config);
        if (layout != null) b.setLayout((Layout<? extends Serializable>) layout);
        b.setFilter(filter);
        return b.build();
    }

    /** beta9 rolled over at every start; later versions roll only a file of at least the given size, and an empty file needs no rollover. */
    public static org.apache.logging.log4j.core.appender.rolling.OnStartupTriggeringPolicy onStartupPolicy() {
        return org.apache.logging.log4j.core.appender.rolling.OnStartupTriggeringPolicy.createPolicy(1);
    }

    public static org.apache.logging.log4j.core.appender.rolling.DefaultRolloverStrategy rolloverStrategy(String max, String min, String fileIndex,
            String compressionLevel, Configuration config) {
        return org.apache.logging.log4j.core.appender.rolling.DefaultRolloverStrategy.createStrategy(max, min, fileIndex, compressionLevel, null, true, config);
    }

    /** beta9's factory had no buffer size; null keeps the default. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static org.apache.logging.log4j.core.appender.RollingRandomAccessFileAppender rollingAppender(String fileName, String filePattern,
            String append, String name, String immediateFlush, org.apache.logging.log4j.core.appender.rolling.TriggeringPolicy policy,
            org.apache.logging.log4j.core.appender.rolling.RolloverStrategy strategy, Layout layout, Filter filter, String ignore, String advertise,
            String advertiseURI, Configuration config) {
        return org.apache.logging.log4j.core.appender.RollingRandomAccessFileAppender.createAppender(fileName, filePattern, append, name, immediateFlush,
                null, policy, strategy, (Layout<? extends Serializable>) layout, filter, ignore, advertise, advertiseURI, config);
    }

    /** log4j 2.0-beta9's {@code Logger.log(Marker, fqcn, Level, Message, Throwable)}; later versions call it {@code logMessage} with the arguments reordered. */
    public static void log(org.apache.logging.log4j.core.Logger logger, org.apache.logging.log4j.Marker marker, String fqcn,
            org.apache.logging.log4j.Level level, org.apache.logging.log4j.message.Message message, Throwable t) {
        logger.logMessage(fqcn, level, marker, message, t);
    }
}
