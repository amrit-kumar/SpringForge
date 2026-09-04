package com.springforge.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * An ISO 4217 currency code the JDK recognises: {@code "GBP"}, not {@code "gbp"}, {@code "£"} or
 * {@code "POUNDS"}.
 *
 * <p>The constraint every service that handles money ends up writing for itself, usually as a
 * three-capital-letters regex that happily accepts {@code "ZZZ"}. This checks against
 * {@link java.util.Currency} instead, so a code is valid exactly when the platform itself knows the
 * currency.
 *
 * <p>Null counts as valid, as with every Bean Validation constraint - pair it with {@code @NotNull} when the
 * value is required.
 */
@Documented
@Constraint(validatedBy = CurrencyCodeValidator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrencyCode {

    String message() default "must be an ISO 4217 currency code, such as GBP";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
