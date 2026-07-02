package com.example.commentbackend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Rejects any request to a protected path that doesn't present the correct
 * X-API-Key header. This is a shared-secret check, not device attestation —
 * it stops opportunistic/unauthenticated traffic from hitting the endpoint,
 * but a key embedded in an APK can be extracted by a motivated attacker via
 * decompilation. See the README for the stronger option (Play Integrity API)
 * if you need real guarantees that requests come from an unmodified copy of
 * your app.
 */
public class ApiKeyAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(ApiKeyAuthFilter.class);
    private static final String HEADER_NAME = "X-API-Key";

    private final String expectedApiKey;

    public ApiKeyAuthFilter(String expectedApiKey) {
        this.expectedApiKey = expectedApiKey;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        if (!StringUtils.hasText(expectedApiKey)) {
            log.warn("security.api-key is not set (API_KEY env var) — refusing all requests until it is configured");
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Server is missing its API key configuration");
            return;
        }

        String provided = request.getHeader(HEADER_NAME);
        if (provided == null || !constantTimeEquals(provided, expectedApiKey)) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Missing or invalid " + HEADER_NAME);
            return;
        }

        filterChain.doFilter(request, response);
    }

    /**
     * Avoids leaking timing information about how many leading characters matched,
     * which a naive String.equals() comparison can expose.
     */
    private boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8)
        );
    }
}
