package com.springforge.idempotency;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Makes a handler safe to retry.
 *
 * <pre>
 *   &#64;Idempotent
 *   &#64;PostMapping("/payments")
 *   public PaymentResponse create(&#64;RequestBody PaymentRequest request) { ... }
 * </pre>
 *
 * <p>The caller sends an {@code Idempotency-Key} header. The first request runs the method and the
 * result is remembered against that key; a repeat with the same key returns the stored result
 * without running the method again.
 *
 * <p>This is the problem worth solving once rather than per service: a client whose request times
 * out cannot tell whether it succeeded, so it either retries and risks doing the thing twice, or
 * does not and risks never doing it. Implemented properly once and copy-pasted twice is how the
 * subtle version of that bug spreads.
 *
 * @see IdempotencyAspect for what "properly" means here, and what it deliberately does not cover
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {

    /** Header carrying the key. Overridable because not every organisation spells it the same way. */
    String header() default "Idempotency-Key";

    /**
     * Whether a request without the header is rejected or simply runs unguarded.
     *
     * <p>Defaults to false - permissive - because turning a working endpoint into a 400 the moment
     * someone adds an annotation is a poor way to introduce a library. Payments endpoints should set
     * it true.
     */
    boolean required() default false;
}
