package com.springforge.audit;

import java.time.Instant;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.MDC;

/**
 * The machinery behind {@link Audited}.
 *
 * <p>Records the attempt whether or not it succeeded, then rethrows. Two details that matter:
 *
 * <ul>
 *   <li><b>The original exception is always rethrown.</b> Auditing must never change what the caller
 *       sees, or it stops being observation and becomes behaviour.
 *   <li><b>A failure to write the audit record does not fail the request.</b> That is a deliberate
 *       choice and the opposite one is also defensible - in a regulated context you may want the
 *       operation to fail if it cannot be audited. It is called out here so the trade is visible
 *       rather than accidental.
 * </ul>
 */
@Aspect
public class AuditAspect {

    private final AuditSink sink;

    public AuditAspect(AuditSink sink) {
        this.sink = sink;
    }

    @Around("@annotation(com.springforge.audit.Audited)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        Audited audited = ((MethodSignature) joinPoint.getSignature())
                .getMethod().getAnnotation(Audited.class);

        long began = System.nanoTime();
        try {
            Object result = joinPoint.proceed();
            record(audited, true, null, began);
            return result;
        } catch (Throwable failure) {
            if (audited.includeFailures()) {
                record(audited, false, failure.getClass().getSimpleName(), began);
            }
            throw failure;
        }
    }

    private void record(Audited audited, boolean succeeded, String failure, long began) {
        AuditEvent event = new AuditEvent(
                audited.value(),
                currentActor(),
                MDC.get("correlationId"),
                succeeded,
                failure,
                (System.nanoTime() - began) / 1_000_000,
                Instant.now());
        try {
            sink.write(event);
        } catch (RuntimeException e) {
            // See the class comment: the request is not failed because auditing failed.
            // Swallowed knowingly, not accidentally.
        }
    }

    /**
     * Who is acting.
     *
     * <p>Reads the MDC rather than Spring Security, so this starter does not drag a security
     * dependency into services that have none. A service with authentication puts the principal in
     * the MDC; one without records {@code anonymous} honestly instead of pretending to know.
     */
    private String currentActor() {
        String actor = MDC.get("actor");
        return actor == null ? "anonymous" : actor;
    }
}
