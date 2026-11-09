package com.springforge.web;

import org.springframework.core.MethodParameter;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * One error shape for every service that takes this starter.
 *
 * <p>The problem being solved is organisational rather than technical. Left alone, one service
 * returns a bare JSON object, another a stack trace, a third an HTML page - and every client ends up
 * writing per-service parsing. RFC 9457 problem documents are the standard answer; this makes them
 * the default instead of something each team has to remember to configure.
 *
 * <p>Two things it adds beyond Spring's own handling:
 *
 * <ul>
 *   <li><b>Field-level validation errors.</b> Spring says "Invalid request content." and stops,
 *       which leaves the caller guessing which field it disliked.
 *   <li><b>A correlation id on every error.</b> When somebody reports "I got a 500 around 2pm", the
 *       id in their response is what finds the log line.
 * </ul>
 *
 * <p>It deliberately does not catch {@code Throwable}. Spring handles the exceptions it recognises
 * better than a blanket catch would, and swallowing an {@code Error} would hide an
 * {@code OutOfMemoryError} behind a tidy JSON body.
 */
@RestControllerAdvice
public class ProblemDetailAdvice extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ProblemDetailAdvice.class);

    private final ProblemDetailProperties properties;

    public ProblemDetailAdvice(ProblemDetailProperties properties) {
        this.properties = properties;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        Map<String, String> fields = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                // First complaint per field only. Five variations of "must not be blank" for one
                // field helps nobody.
                fields.putIfAbsent(error.getField(),
                        error.getDefaultMessage() == null ? "invalid" : error.getDefaultMessage()));

        ProblemDetail body = ex.getBody();
        body.setDetail("one or more fields are invalid");
        body.setProperty("errors", fields);
        decorate(body, "validation-failed");

        return handleExceptionInternal(ex, body, headers, status, request);
    }

    /**
     * Last resort for exceptions nothing else claimed.
     *
     * <p>The message returned is deliberately generic while the real one goes to the log under the
     * same correlation id. An exception message can carry a SQL fragment, a file path or an internal
     * hostname, and handing those to a caller is a small information leak that costs nothing to
     * avoid.
     */
    /**
     * The same body for a bad query or path parameter as for a bad request body.
     *
     * <p>Spring validates constrained controller parameters itself and raises
     * {@code HandlerMethodValidationException}. The default handling turns that into a 400 that does not say
     * which parameter was wrong - so a client that has learned to read {@code errors} from a body failure
     * gets nothing useful from a query-string failure. Here both arrive in the same shape. When a method has
     * constrained parameters, Spring validates its {@code @Valid} body through this same path, so body
     * fields are reported under their own names exactly as before.
     */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (ParameterValidationResult result : ex.getParameterValidationResults()) {
            if (result instanceof ParameterErrors body) {
                body.getFieldErrors().forEach(error -> fields.putIfAbsent(error.getField(),
                        error.getDefaultMessage() == null ? "invalid" : error.getDefaultMessage()));
            } else {
                String name = nameOf(result.getMethodParameter());
                result.getResolvableErrors().forEach(error -> fields.putIfAbsent(name,
                        error.getDefaultMessage() == null ? "invalid" : error.getDefaultMessage()));
            }
        }
        ProblemDetail body = ex.getBody();
        body.setDetail("one or more fields are invalid");
        body.setProperty("errors", fields);
        decorate(body, "validation-failed");
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    /**
     * The name the client actually used: the {@code @RequestParam} or {@code @PathVariable} name when one is
     * given, which is the only name there is when a consumer compiled without {@code -parameters}.
     */
    private static String nameOf(MethodParameter parameter) {
        RequestParam query = parameter.getParameterAnnotation(RequestParam.class);
        if (query != null) {
            String given = query.name().isEmpty() ? query.value() : query.name();
            if (!given.isEmpty()) {
                return given;
            }
        }
        PathVariable path = parameter.getParameterAnnotation(PathVariable.class);
        if (path != null) {
            String given = path.name().isEmpty() ? path.value() : path.name();
            if (!given.isEmpty()) {
                return given;
            }
        }
        String declared = parameter.getParameterName();
        return declared != null ? declared : "arg" + parameter.getParameterIndex();
    }

    @ExceptionHandler(RuntimeException.class)
    public ProblemDetail handleUnexpected(RuntimeException ex, HttpServletRequest request) {
        ProblemDetail body = ProblemDetail.forStatus(HttpStatus.INTERNAL_SERVER_ERROR);
        body.setTitle("Internal Server Error");
        body.setDetail("the request could not be completed");
        String correlationId = decorate(body, "internal-error");

        log.error("unhandled exception [{}] on {} {}",
                correlationId, request.getMethod(), request.getRequestURI(), ex);

        if (properties.includeStackTrace()) {
            body.setProperty("exception", ex.getClass().getName());
            body.setProperty("message", ex.getMessage());
        }
        return body;
    }

    /** @return the correlation id, so the caller can log the same one it just returned */
    private String decorate(ProblemDetail body, String type) {
        // The request's own id when there is one - the id in the X-Correlation-Id header, on every log line and on the
        // trace - so an id quoted from an error body finds all of them. A fresh id only when nothing set one. The MDC
        // key is shared by name because this starter must not depend on springforge-observability (ADR-0001).
        String correlationId = org.slf4j.MDC.get("correlationId");
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }
        body.setProperty("correlationId", correlationId);
        body.setProperty("timestamp", Instant.now().toString());
        body.setType(URI.create(properties.typeBaseUri() + type));
        return correlationId;
    }
}
