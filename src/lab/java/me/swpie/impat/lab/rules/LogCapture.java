package me.swpie.impat.lab.rules;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

import java.util.ArrayList;
import java.util.List;

/** Keeps every ERROR or FATAL log line written while the server runs, so a run can check its own window. */
public final class LogCapture {
    private static final List<String> LINES = new ArrayList<>();
    private static boolean installed;

    private LogCapture() {
    }

    public static synchronized void install() {
        if (installed) return;
        if (!(LogManager.getContext(false) instanceof LoggerContext context)) return;
        var appender = new AbstractAppender("ImpmatLabErrors", null, null, true, Property.EMPTY_ARRAY) {
            @Override
            public void append(LogEvent event) {
                if (!event.getLevel().isMoreSpecificThan(Level.ERROR)) return;
                String line = "[" + event.getThreadName() + "/" + event.getLevel() + "] [" + event.getLoggerName() + "]: "
                        + event.getMessage().getFormattedMessage();
                if (event.getThrown() != null) line += " (" + event.getThrown() + ")";
                synchronized (LogCapture.class) {
                    LINES.add(line);
                }
            }
        };
        appender.start();
        context.getConfiguration().getRootLogger().addAppender(appender, Level.ERROR, null);
        context.updateLoggers();
        installed = true;
    }

    public static synchronized boolean installed() {
        return installed;
    }

    /** A position to read new lines from. */
    public static synchronized int mark() {
        return LINES.size();
    }

    public static synchronized List<String> since(int mark) {
        return List.copyOf(LINES.subList(Math.min(mark, LINES.size()), LINES.size()));
    }
}
