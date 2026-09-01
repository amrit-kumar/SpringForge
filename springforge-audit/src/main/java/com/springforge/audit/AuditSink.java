package com.springforge.audit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Where audit records go.
 *
 * <p>An interface because the destination is a service-level decision: a table, a Kafka topic, a
 * SIEM. The starter provides the behaviour and lets the consumer decide where it lands.
 */
public interface AuditSink {

    void write(AuditEvent event);

    /**
     * Default sink: a dedicated logger.
     *
     * <p>Chosen over "no default" because a starter that refuses to start until you configure a
     * database is a starter people work around. Chosen over a database default because guessing a
     * schema on someone's behalf is worse.
     *
     * <p>The logger name is fixed and separate from application logging on purpose, so an operator
     * can route {@code springforge.audit} to its own appender and retention without touching
     * anything else.
     */
    final class Logging implements AuditSink {

        private static final Logger audit = LoggerFactory.getLogger("springforge.audit");

        @Override
        public void write(AuditEvent event) {
            audit.info("action={} actor={} outcome={} failure={} durationMs={} correlationId={}",
                    event.action(),
                    event.actor(),
                    event.succeeded() ? "SUCCESS" : "FAILURE",
                    event.failure() == null ? "-" : event.failure(),
                    event.durationMillis(),
                    event.correlationId() == null ? "-" : event.correlationId());
        }
    }

    /** Keeps events in memory so a demo can show what was recorded. Not for production. */
    final class Recording implements AuditSink {

        private final List<AuditEvent> events = Collections.synchronizedList(new ArrayList<>());

        @Override
        public void write(AuditEvent event) {
            events.add(event);
        }

        public List<AuditEvent> events() {
            return List.copyOf(events);
        }
    }
}
