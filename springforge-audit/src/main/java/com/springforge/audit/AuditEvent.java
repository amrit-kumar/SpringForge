package com.springforge.audit;

import java.time.Instant;

/**
 * One audited action.
 *
 * @param action        what was attempted, from {@link Audited#value()}
 * @param actor         who attempted it, or {@code anonymous}
 * @param correlationId ties this record to the request's log lines
 * @param succeeded     whether the method completed or threw
 * @param failure       the exception type when it threw; never the message
 * @param durationMillis how long it took
 * @param at            when it happened
 *
 * <p>The failure records the exception <i>type</i> and not its message on purpose. Messages carry
 * hostnames, SQL fragments and occasionally customer data, and an audit log is exactly the sort of
 * long-lived, widely-read store where that becomes a problem later.
 */
public record AuditEvent(
        String action,
        String actor,
        String correlationId,
        boolean succeeded,
        String failure,
        long durationMillis,
        Instant at) {
}
