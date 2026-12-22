package dev.modding.legacyconnector.compat.jdk;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.message.Message;
import org.apache.logging.log4j.message.MessageFactory;
import org.apache.logging.log4j.spi.AbstractLogger;
import org.apache.logging.log4j.spi.ExtendedLoggerWrapper;

/**
 * log4j 2.0-beta9's {@code AbstractLoggerWrapper}, later replaced by {@link ExtendedLoggerWrapper}, which has no
 * {@code log(Marker, fqcn, Level, Message, Throwable)}. The SLF4J binding of that time, shaded by UniLib, logs through it.
 */
public class AbstractLoggerWrapper extends ExtendedLoggerWrapper {
    private static final long serialVersionUID = 1L;

    public AbstractLoggerWrapper(AbstractLogger logger, String name, MessageFactory messageFactory) {
        super(logger, name, messageFactory);
    }

    public void log(Marker marker, String fqcn, Level level, Message message, Throwable t) {
        logMessage(fqcn, level, marker, message, t);
    }
}
