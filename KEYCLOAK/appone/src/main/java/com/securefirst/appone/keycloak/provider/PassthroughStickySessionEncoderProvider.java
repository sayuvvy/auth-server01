package com.securefirst.appone.keycloak.provider;

import org.keycloak.sessions.StickySessionEncoderProvider;

/**
 * A no-op StickySessionEncoderProvider suitable for single-node / embedded Keycloak.
 * Sticky session routing is only meaningful in a clustered deployment; here we simply
 * pass session IDs through unchanged and never attach a route suffix.
 */
public class PassthroughStickySessionEncoderProvider implements StickySessionEncoderProvider {

    @Override
    public String encodeSessionId(String sessionId) {
        // No sticky-session route to append — return as-is.
        return sessionId;
    }

    @Override
    public String decodeSessionId(String sessionId) {
        // Nothing was encoded — return as-is.
        return sessionId;
    }

    @Override
    public boolean shouldAttachRoute() {
        // Single node: never need to attach a route.
        return false;
    }

    @Override
    public void close() {
        // nothing to release
    }
}
