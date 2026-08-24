package com.springforge.idempotency;

import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

/**
 * The machinery behind {@link Idempotent}.
 *
 * <p>Reads the key from the current request, returns a remembered result if there is one, otherwise
 * runs the method and remembers what it returned.
 *
 * <p><b>What this does not do, and why saying so matters.</b> There is no lock between the lookup
 * and the store, so two genuinely simultaneous requests with the same key can both miss the cache
 * and both execute. That window is small but real. Closing it needs the store to support an atomic
 * claim - {@code SET key NX} in Valkey, or a unique constraint and a caught violation as FinCore
 * does with its {@code idempotency_key} table.
 *
 * <p>That limitation is documented rather than hidden because a library that quietly provides
 * *nearly* idempotency is more dangerous than one that provides none: teams stop thinking about the
 * problem. This is honest retry protection, not a distributed lock.
 *
 * <p>Only successful calls are remembered. Caching a failure would turn a transient error into a
 * permanent one for that key, and the retry the client is about to send is exactly the thing that
 * should be allowed to work.
 */
@Aspect
public class IdempotencyAspect {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyAspect.class);

    private final IdempotencyStore store;

    public IdempotencyAspect(IdempotencyStore store) {
        this.store = store;
    }

    @Around("@annotation(com.springforge.idempotency.Idempotent)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        Idempotent annotation = ((MethodSignature) joinPoint.getSignature())
                .getMethod().getAnnotation(Idempotent.class);

        String key = keyFromRequest(annotation.header());

        if (key == null || key.isBlank()) {
            if (annotation.required()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        annotation.header() + " header is required for this operation");
            }
            // Permissive by default. Turning a working endpoint into a 400 the moment somebody adds
            // an annotation is a poor way to introduce a library.
            return joinPoint.proceed();
        }

        Object remembered = store.find(key);
        if (remembered != null) {
            log.debug("replaying remembered result for idempotency key {}", key);
            return remembered;
        }

        Object result = joinPoint.proceed();
        if (result != null) {
            store.remember(key, result);
        }
        return result;
    }

    /**
     * Reads the header off the request bound to this thread.
     *
     * <p>Returns null outside a web request rather than throwing: the annotation may sit on a method
     * that is also called internally, and refusing to run in that case would be surprising.
     */
    private String keyFromRequest(String header) {
        var attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servlet)) {
            return null;
        }
        HttpServletRequest request = servlet.getRequest();
        return request.getHeader(header);
    }
}
