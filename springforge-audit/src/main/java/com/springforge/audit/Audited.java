package com.springforge.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Records that something happened, who did it, and whether it worked.
 *
 * <pre>
 *   &#64;Audited("PAYMENT_CREATE")
 *   &#64;PostMapping("/payments")
 *   public PaymentResponse create(...) { ... }
 * </pre>
 *
 * <p>Audit is the thing every service bolts on late and inconsistently — usually the week compliance
 * asks for it, by which time the interesting history is gone. Making it an annotation means it costs
 * one line at the point where the decision is actually made, rather than a logging convention
 * everyone implements slightly differently.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audited {

    /** Action name, e.g. {@code PAYMENT_CREATE}. Kept coarse so the audit log stays readable. */
    String value();

    /**
     * Whether to record failed attempts as well as successful ones.
     *
     * <p>Defaults to true. A rejected attempt is usually the more interesting record — successful
     * operations are visible in the data anyway, whereas "someone tried to do this and was refused"
     * exists nowhere else.
     */
    boolean includeFailures() default true;
}
