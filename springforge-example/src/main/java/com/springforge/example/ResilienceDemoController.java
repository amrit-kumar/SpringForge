package com.springforge.example;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

/**
 * SF-12: a dependency having a bad day, and a caller that did not configure anything.
 *
 * <p>{@code /call-slow} reaches {@code /slow} through a {@code RestClient} built from the injected builder with no
 * timeout set anywhere in this class. What happens next is entirely springforge-resilience's defaults: its read
 * timeout cuts each call short, and once enough calls have failed the breaker stops making them.
 */
@RestController
public class ResilienceDemoController {

    private final RestClient self;

    public ResilienceDemoController(RestClient.Builder builder, @Value("${server.port}") int port) {
        this.self = builder.baseUrl("http://localhost:" + port).build();
    }

    /** Stands in for the slow dependency. */
    @GetMapping("/slow")
    public String slow(@RequestParam(defaultValue = "3000") long ms) throws InterruptedException {
        Thread.sleep(ms);
        return "replied after " + ms + " ms";
    }

    @GetMapping("/call-slow")
    @CircuitBreaker(name = "slowDependency", fallbackMethod = "degraded")
    public Map<String, Object> callSlow(@RequestParam(defaultValue = "3000") long ms) {
        return Map.of("status", "ok", "reply", self.get().uri("/slow?ms={ms}", ms).retrieve().body(String.class));
    }

    /** The breaker's answer, both when a call failed and when the open breaker refused to make one. */
    public Map<String, Object> degraded(long ms, Throwable cause) {
        return Map.of("status", "degraded", "reason", cause.getClass().getSimpleName());
    }
}
