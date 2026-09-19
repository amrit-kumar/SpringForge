package com.springforge.observability;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Puts a correlation id on every request and every log line it produces.
 *
 * <p>Without one, following a single request through three services means guessing from timestamps.
 * With one, it is a grep. The id is accepted from the incoming header when a caller already has a
 * trace going, and generated when it does not - so the first service in a chain starts it and
 * everyone downstream inherits it rather than each inventing their own.
 *
 * <p>Runs at the very front of the filter chain on purpose: an id created after authentication is
 * useless for debugging authentication failures, which are exactly the ones people ask about.
 *
 * <p><b>The MDC must be cleared in a finally block.</b> Servlet containers pool threads, so an id
 * left behind leaks onto the next unrelated request handled by that thread - which is worse than no
 * correlation id at all, because it is confidently wrong.
 */
public class CorrelationIdFilter extends OncePerRequestFilter implements Ordered {

    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    private final int order;
    private final Tracer tracer;

    public CorrelationIdFilter(int order) {
        this(order, null);
    }

    /**
     * @param tracer when present, a request that arrives without a correlation id is given the current trace
     *     id rather than a random one - so the id a user quotes from an error response opens the trace directly
     */
    public CorrelationIdFilter(int order, Tracer tracer) {
        this.order = order;
        this.tracer = tracer;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String correlationId = request.getHeader(HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = traceIdOrRandom();
        } else if (correlationId.length() > 128) {
            // A header is caller-controlled input. Truncating keeps a hostile or broken client from
            // writing unbounded data into every log line this request touches.
            correlationId = correlationId.substring(0, 128);
        }

        MDC.put(MDC_KEY, correlationId);
        tagCurrentSpan(correlationId);
        response.setHeader(HEADER, correlationId);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_KEY);
        }
    }

    private String traceIdOrRandom() {
        Span span = tracer == null ? null : tracer.currentSpan();
        String traceId = span == null ? null : span.context().traceId();
        // A no-op tracer hands back an empty id rather than null; that is no more use as a correlation id.
        return traceId == null || traceId.isBlank() ? UUID.randomUUID().toString() : traceId;
    }

    /**
     * Records the correlation id on the span, so an id the caller supplied - which is not the trace id - can
     * still be searched for in the tracing UI.
     */
    private void tagCurrentSpan(String correlationId) {
        Span span = tracer == null ? null : tracer.currentSpan();
        if (span != null) {
            span.tag("correlation.id", correlationId);
        }
    }

    @Override
    public int getOrder() {
        return order;
    }
}
