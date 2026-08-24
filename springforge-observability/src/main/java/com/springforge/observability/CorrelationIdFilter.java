package com.springforge.observability;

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

    public CorrelationIdFilter(int order) {
        this.order = order;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String correlationId = request.getHeader(HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        } else if (correlationId.length() > 128) {
            // A header is caller-controlled input. Truncating keeps a hostile or broken client from
            // writing unbounded data into every log line this request touches.
            correlationId = correlationId.substring(0, 128);
        }

        MDC.put(MDC_KEY, correlationId);
        response.setHeader(HEADER, correlationId);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_KEY);
        }
    }

    @Override
    public int getOrder() {
        return order;
    }
}
