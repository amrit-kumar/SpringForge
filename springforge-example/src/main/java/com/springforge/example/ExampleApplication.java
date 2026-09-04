package com.springforge.example;

import com.springforge.validation.CurrencyCode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import org.springframework.web.bind.annotation.RequestParam;

import com.springforge.audit.AuditSink;
import com.springforge.audit.Audited;
import com.springforge.idempotency.Idempotent;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Demonstrates every starter, and configures none of them.
 *
 * <p>That is the claim being made: a service adds the dependencies and gets a consistent error
 * contract, correlation ids on every log line, and retry-safe endpoints - without a line of setup.
 * If this application needed configuration to make those work, the starters would have failed at
 * the one thing they exist for.
 *
 * <p>Note there is no {@code @EnableAspectJAutoProxy}, no filter registration, and no
 * {@code @ControllerAdvice} here. All of it arrives through auto-configuration.
 */
@SpringBootApplication
@RestController
public class ExampleApplication {

    private static final Logger log = LoggerFactory.getLogger(ExampleApplication.class);

    private final AtomicLong executions = new AtomicLong();

    private final AuditSink.Recording auditTrail;

    /**
     * The sink is injected, not constructed here, so what this endpoint shows is the bean the
     * context actually resolved - which is the whole point of the override demonstration.
     *
     * <p>It is declared in {@link ExampleAuditConfiguration} rather than on this class. A
     * {@code @Bean} method on a class that also injects that bean is a circular reference, which
     * Spring refuses by default - and rightly so.
     */
    public ExampleApplication(AuditSink sink) {
        this.auditTrail = (AuditSink.Recording) sink;
    }

    public static void main(String[] args) {
        SpringApplication.run(ExampleApplication.class, args);
    }

    public record CreateAccountRequest(
            @NotBlank String name,
            @Email @NotBlank String email,
            @Positive long openingBalanceMinor) {
    }

    public record AccountResponse(String id, String name, long executionCount) {
    }

    /**
     * Retry-safe. Send the same {@code Idempotency-Key} twice and the method body runs once - which
     * {@code executionCount} in the response makes visible.
     */
    @Audited("ACCOUNT_CREATE")
    @Idempotent
    @PostMapping("/accounts")
    public AccountResponse create(@Valid @RequestBody CreateAccountRequest request) {
        long count = executions.incrementAndGet();
        // Logged so the correlation id from the filter can be seen attached to real work.
        log.info("creating account for {} (body executed {} times)", request.email(), count);
        return new AccountResponse(UUID.randomUUID().toString(), request.name(), count);
    }

    /** Throws on purpose, to show what an unhandled exception looks like to a caller. */
    public record Money(@Positive long amountMinor, @NotNull @CurrencyCode String currency) {
    }

    /**
     * SF-05. The currency is checked against the JDK's own list, in the body and in the query string alike,
     * and a failure in either comes back in the same problem-details shape.
     */
    @PostMapping("/quotes")
    public Map<String, Object> quote(@Valid @RequestBody Money money,
            @RequestParam(defaultValue = "GBP") @CurrencyCode String settleIn,
            @RequestParam(defaultValue = "1") @Min(1) @Max(365) int days) {
        return Map.of("amountMinor", money.amountMinor(), "currency", money.currency(),
                "settleIn", settleIn, "days", days);
    }

    @Audited("DELIBERATE_FAILURE")
    @GetMapping("/boom")
    public String boom() {
        throw new IllegalStateException("database credentials rejected for user svc_payments@10.0.3.7");
    }

    @GetMapping("/health-ish")
    public String ok() {
        return "ok";
    }

    /** Shows what the audit starter recorded, so the demo can prove it rather than assert it. */
    @GetMapping("/audit-trail")
    public java.util.List<com.springforge.audit.AuditEvent> auditTrail() {
        return auditTrail.events();
    }
}
