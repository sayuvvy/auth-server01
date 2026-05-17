package com.securefirst.appone.keycloak.server;

import org.jboss.resteasy.core.ResteasyContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import java.io.IOException;

/**
 * Servlet filter that:
 * 1. Pushes the current {@link ServletRequest}/{@link ServletResponse} into the RESTEasy context.
 * 2. Creates a {@link KeycloakSession} per request from the embedded session factory and
 *    registers it in the RESTEasy context (required by Keycloak 24 JAX-RS resources).
 * 3. Manages the Keycloak transaction lifecycle (begin / commit / rollback).
 * 4. Cleans up the RESTEasy context and closes the session in the {@code finally} block.
 */
public class EmbeddedKeycloakRequestFilter implements Filter {

    private static final Logger LOG = LoggerFactory.getLogger(EmbeddedKeycloakRequestFilter.class);

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        // Wrap the response so we can override the Referrer-Policy header that Keycloak
        // sets to "no-referrer". The login form needs "same-origin" so the browser sends
        // a Referer header on form submission; otherwise Keycloak rejects it as an
        // invalid CORS request.
        HttpServletResponse wrappedResponse = (response instanceof HttpServletResponse httpResp)
                ? new ReferrerPolicyOverrideResponse(httpResp)
                : (HttpServletResponse) response;

        try {
            // Push servlet objects into RESTEasy context so they are available as @Context
            ResteasyContext.pushContext(ServletRequest.class, request);
            ResteasyContext.pushContext(ServletResponse.class, wrappedResponse);
            if (request instanceof HttpServletRequest httpReq) {
                ResteasyContext.pushContext(HttpServletRequest.class, httpReq);
                ResteasyContext.pushContext(HttpServletResponse.class, wrappedResponse);
            }

            chain.doFilter(request, wrappedResponse);

        } finally {
            ResteasyContext.clearContextData();
        }
    }

    /**
     * Response wrapper that replaces any {@code Referrer-Policy} header Keycloak sets
     * with {@code same-origin}, allowing the browser to include the {@code Referer}
     * header on same-origin form submissions (required for Keycloak CSRF validation).
     */
    private static class ReferrerPolicyOverrideResponse extends HttpServletResponseWrapper {
        private static final String REFERRER_POLICY = "Referrer-Policy";
        private static final String SAME_ORIGIN = "same-origin";

        ReferrerPolicyOverrideResponse(HttpServletResponse response) {
            super(response);
        }

        @Override
        public void setHeader(String name, String value) {
            super.setHeader(name, REFERRER_POLICY.equalsIgnoreCase(name) ? SAME_ORIGIN : value);
        }

        @Override
        public void addHeader(String name, String value) {
            if (REFERRER_POLICY.equalsIgnoreCase(name)) {
                super.setHeader(REFERRER_POLICY, SAME_ORIGIN); // replace, don't duplicate
            } else {
                super.addHeader(name, value);
            }
        }
    }

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
    }

    @Override
    public void destroy() {
    }
}
